package com.codesupreme.elehbermarket.service.impl.order;

import com.codesupreme.elehbermarket.dao.order.OrderMessageRepository;
import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import com.codesupreme.elehbermarket.merchant.AppAuth;
import com.codesupreme.elehbermarket.merchant.AppSession;
import com.codesupreme.elehbermarket.merchant.MerchantAuth;
import com.codesupreme.elehbermarket.model.order.Order;
import com.codesupreme.elehbermarket.model.order.OrderMessage;
import com.codesupreme.elehbermarket.push.OrderAlerts;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v9")
@RequiredArgsConstructor
public class OrderChat {
    private final OrderRepository orders;
    private final OrderMessageRepository messages;
    private final OrderAlerts alerts;
    private final com.codesupreme.elehbermarket.push.MarketAlertRepository inbox;
    private final AppAuth auth;

    public record Input(String text, String requestId) {}
    public record Message(Long id, String senderRole, String text, Instant createdAt) {
        static Message from(OrderMessage m) {
            return new Message(m.getId(), m.getSenderRole(), m.getBody(), m.getCreatedAt());
        }
    }
    public record History(boolean active, List<Message> items, long through) {}

    private boolean participant(Order o, AppSession session) {
        if (o.getCourierId() == null) return false;
        return switch(session.getRole()) {
            case "CUSTOMER" -> session.getOwnerId().equals(o.getCustomerId());
            case "COURIER" -> session.getOwnerId().equals(o.getCourierId());
            default -> false;
        };
    }

    private final com.codesupreme.elehbermarket.push.PushAccess access;

    @GetMapping("/admin/orders/{id}/messages")
    @Transactional(readOnly=true)
    public History admin(@PathVariable Long id,@RequestParam(defaultValue="0") Long afterId,
                         jakarta.servlet.http.HttpServletRequest req) {
        access.require("ADMIN",req);
        var order=orders.findById(id).orElseThrow(ShoppingOrders::missing);
        var items=messages.findTop100ByOrderIdAndIdGreaterThanOrderByIdAsc(id,afterId);
        return new History("DELIVERING".equals(order.getStatus()),items.stream().map(Message::from).toList(),0);
    }

    @GetMapping("/order/{id}/messages")
    @Transactional(readOnly = true)
    public History history(@PathVariable Long id, @RequestParam(defaultValue = "0") Long afterId) {
        var session = auth.current();
        var order = orders.findById(id).filter(o -> participant(o, session)).orElseThrow(ShoppingOrders::missing);
        long through = inbox.lastChat(session.getRole(), session.getOwnerId(), id);
        var items = messages.findTop100ByOrderIdAndIdGreaterThanOrderByIdAsc(id, afterId);
        return new History("DELIVERING".equals(order.getStatus()), items.stream().map(Message::from).toList(),items.size()<100?through:0);
    }

    @PostMapping("/order/{id}/messages")
    @Transactional
    public Message send(@PathVariable Long id, @RequestBody Input input) {
        var session = auth.current();
        var order = orders.lockById(id).filter(o -> participant(o, session)).orElseThrow(ShoppingOrders::missing);
        String text = MerchantAuth.required(input.text(), 1000, "Mesaj");
        String key = ShoppingOrders.requestKey(input.requestId());
        var prior = messages.findByOrderIdAndSenderRoleAndRequestId(id, session.getRole(), key);
        if (prior.isPresent()) {
            if (prior.get().getBody().equals(text)) return Message.from(prior.get());
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Mesaj nömrəsi artıq istifadə olunub.");
        }
        if (!"DELIVERING".equals(order.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bu sifariş üçün çat bağlanıb.");
        }
        var message = new OrderMessage();
        message.setOrderId(id);
        message.setSenderRole(session.getRole());
        message.setBody(text);
        message.setRequestId(key);
        message.setCreatedAt(Instant.now());
        messages.save(message);
        alerts.message(order, session.getRole());
        return Message.from(message);
    }
}
