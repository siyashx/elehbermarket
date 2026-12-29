package com.codesupreme.elehbermarket.api.order.controller;

import com.codesupreme.elehbermarket.dto.order.OrderDto;
import com.codesupreme.elehbermarket.service.impl.order.ShoppingOrders;
import com.codesupreme.elehbermarket.service.inter.order.OrderService;
import com.codesupreme.elehbermarket.merchant.AppAuth;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v9/order")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final ShoppingOrders shopping;
    @Value("${market.merchant-enabled:false}")
    private boolean merchantEnabled;
    private final AppAuth appAuth;

    @PostMapping
    public ResponseEntity<OrderDto> create(@RequestBody OrderDto dto) {
        dto.setCustomerId(appAuth.current().getOwnerId());
        if (dto.getProducts() == null || dto.getProducts().isEmpty()) {
            return ResponseEntity.ok(shopping.create(dto));
        }
        if (!merchantEnabled) {
            throw new ResponseStatusException(
                HttpStatus.GONE, "Yeni sifariş vermək üçün tətbiqi yeniləyin.");
        }
        return ResponseEntity.ok(orderService.createOrder(dto));
    }

    @GetMapping
    public ResponseEntity<List<OrderDto>> getAll() {
        return ResponseEntity.ok(shopping.visibleTo(appAuth.current()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(shopping.detail(id, appAuth.current()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<OrderDto> update(@PathVariable Long id, @RequestBody OrderDto dto) {
        dto.setCourierId(appAuth.current().getOwnerId());
        OrderDto updated = orderService.updateOrder(id, dto);
        if (!"DELIVERING".equals(updated.getStatus())) updated.setBlockCode(null);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/{id}/cancel")
    public OrderDto cancel(@PathVariable Long id) {
        return shopping.cancel(id, appAuth.current());
    }

    @PostMapping("/{id}/decline")
    public void decline(@PathVariable Long id) {
        shopping.decline(id, appAuth.current());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        orderService.deleteOrder(id);
        return ResponseEntity.noContent().build();
    }
}
