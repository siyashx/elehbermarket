package com.codesupreme.elehbermarket.service.impl.order;

import com.codesupreme.elehbermarket.dao.customer.CustomerRepository;
import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import com.codesupreme.elehbermarket.dto.order.OrderDto;
import com.codesupreme.elehbermarket.merchant.AppAuth;
import com.codesupreme.elehbermarket.merchant.AppSession;
import com.codesupreme.elehbermarket.merchant.MerchantAuth;
import com.codesupreme.elehbermarket.model.order.Order;
import com.codesupreme.elehbermarket.push.OrderAlerts;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ShoppingOrders {
    private static final Duration WAIT = Duration.ofMinutes(4);
    private final CustomerRepository customers;
    private final OrderRepository orders;
    private final OrderServiceImpl mapper;
    private final AppAuth auth;
    private final OrderAlerts alerts;

    static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Sifariş tapılmadı.");
    }

    static String requestKey(String key) {
        if (key == null) return UUID.randomUUID().toString();
        if (!key.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sorğu nömrəsi düzgün deyil.");
        }
        return key;
    }

    private static String part(String value, String label) {
        var part = MerchantAuth.required(value, 80, label);
        if (part.chars().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + " düzgün deyil.");
        }
        return part;
    }

    @Transactional
    public OrderDto create(OrderDto input) {
        if (!Boolean.TRUE.equals(input.getDeliveryFeeAccepted())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "1 ₼ çatdırılma haqqını təsdiqləyin.");
        }
        String description = MerchantAuth.required(input.getDescription(), 1000, "Sifariş siyahısı");
        String building = part(input.getBuilding(), "Bina");
        String block = part(input.getBlock(), "Blok");
        String floor = part(input.getFloor(), "Mərtəbə");
        String code = input.getBlockCode() == null || input.getBlockCode().isBlank()
            ? "" : part(input.getBlockCode(), "Blokun kodu");
        String note = Objects.toString(input.getCourierNote(), "").trim();
        if (note.length()>500) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Kuryer üçün qeyd 500 simvoldan çox ola bilməz.");
        String requestId = requestKey(input.getRequestId());
        // Serialize retries per customer, even when two submissions arrive together.
        var customer = customers.lockById(input.getCustomerId())
            .filter(c -> !Boolean.TRUE.equals(c.getIsDisable())).orElseThrow(ShoppingOrders::missing);
        var previous = orders.findByCustomerIdAndRequestId(customer.getId(), requestId);
        if (previous.isPresent()) {
            Order old = previous.get();
            if (description.equals(old.getDescription()) && building.equals(old.getBuilding())
                    && block.equals(old.getBlock()) && floor.equals(old.getFloor())
                    && code.equals(old.getBlockCode()) && note.equals(Objects.toString(old.getCourierNote(),""))) return mapper.dto(old);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bu sorğu başqa sifariş üçün istifadə edilib.");
        }
        Instant now = Instant.now();
        Order order = Order.builder()
            .orderType("SHOPPING").customerId(customer.getId()).requestId(requestId)
            .status("CONFIRMED").preparationStatus("READY")
            .date(now.toString()).expiresAt(now.plus(WAIT)).isDisable(false)
            .courierNote(note).description(description).building(building).block(block).floor(floor).blockCode(code)
            .address("Bina " + building + ", blok " + block + ", mərtəbə " + floor)
            .products(new ArrayList<>()).build();
        orders.save(order);
        alerts.shoppingCreated(order);
        return mapper.dto(order);
    }

    private OrderDto view(Order order, AppSession session) {
        var dto = mapper.dto(order);
        if (!order.shopping()) return dto;
        if ("COURIER".equals(session.getRole())) {
            if (!"DELIVERING".equals(order.getStatus()) || !session.getOwnerId().equals(order.getCourierId())) {
                dto.setBlockCode(null);
                if (order.getCourierId()==null) dto.setCourierNote(null);
                dto.setCustomerPhone(null);
            }
            if (order.getCourierId() == null) {
                customers.findById(order.getCustomerId()).ifPresent(c -> dto.setCustomerName(c.getFullName()));
            }
        }
        return dto;
    }

    @Transactional(readOnly = true)
    public List<OrderDto> visibleTo(AppSession session) {
        var feed = "CUSTOMER".equals(session.getRole())
            ? orders.findByCustomerIdOrderByIdAsc(session.getOwnerId())
            : orders.courierFeed(session.getOwnerId(), Instant.now());
        return feed.stream().map(order -> view(order, session)).toList();
    }

    @Transactional(readOnly = true)
    public OrderDto detail(Long id, AppSession session) {
        var order = orders.findById(id).filter(o -> auth.visible(o, session)).orElseThrow(ShoppingOrders::missing);
        if ("COURIER".equals(session.getRole()) && order.getDeclinedBy().contains(session.getOwnerId())) throw missing();
        return view(order, session);
    }

    @Transactional
    public OrderDto cancel(Long id, AppSession session) {
        var order = orders.lockById(id).orElseThrow(ShoppingOrders::missing);
        boolean customer = "CUSTOMER".equals(session.getRole());
        if (!Objects.equals(session.getOwnerId(), customer ? order.getCustomerId() : order.getCourierId())) {
            throw missing();
        }
        if (!"DELIVERING".equals(order.getStatus()) && !(customer && "CONFIRMED".equals(order.getStatus()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Sifariş artıq aktiv deyil.");
        }
        cancelLocked(order, customer ? "Sifarişi müştəri ləğv etdi." : "Sifarişi kuryer ləğv etdi.");
        return view(order, session);
    }

    @Transactional
    public void decline(Long id, AppSession session) {
        if (!"COURIER".equals(session.getRole())) throw missing();
        var order = orders.lockById(id).orElseThrow(ShoppingOrders::missing);
        if (!order.available(Instant.now())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Sifariş artıq aktiv deyil.");
        order.getDeclinedBy().add(session.getOwnerId());
    }

    @Transactional
    public void expire(Long id) {
        var order = orders.lockById(id).orElse(null);
        if (order == null || !order.shopping() || !"CONFIRMED".equals(order.getStatus())
                || order.getCourierId() != null || order.getExpiresAt() == null
                || order.getExpiresAt().isAfter(Instant.now())) return;
        order.setCancelCode("NO_COURIER");
        cancelLocked(order, "4 dəqiqə ərzində kuryer tapılmadığı üçün sifariş ləğv edildi.");
    }

    private void cancelLocked(Order order, String reason) {
        order.setStatus("CANCELLED");
        order.setCancelReason(reason);
        alerts.stage(order, "CANCELLED");
    }
}
