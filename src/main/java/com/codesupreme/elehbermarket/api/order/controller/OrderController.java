package com.codesupreme.elehbermarket.api.order.controller;

import com.codesupreme.elehbermarket.dto.order.OrderDto;
import com.codesupreme.elehbermarket.service.inter.order.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v9/order")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final com.codesupreme.elehbermarket.merchant.AppAuth appAuth;

    @PostMapping
    public ResponseEntity<OrderDto> create(@RequestBody OrderDto dto) {
        dto.setCustomerId(appAuth.current().getOwnerId());
        return ResponseEntity.ok(orderService.createOrder(dto));
    }

    @GetMapping
    public ResponseEntity<List<OrderDto>> getAll() {
        var session=appAuth.current();
        return ResponseEntity.ok(orderService.getAllOrders().stream().filter(o->"CUSTOMER".equals(session.getRole())?session.getOwnerId().equals(o.getCustomerId()):session.getOwnerId().equals(o.getCourierId()) || ("CONFIRMED".equals(o.getStatus()) && o.getCourierId()==null && "READY".equals(o.getPreparationStatus()))).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrderById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<OrderDto> update(@PathVariable Long id, @RequestBody OrderDto dto) {
        dto.setCourierId(appAuth.current().getOwnerId());
        return ResponseEntity.ok(orderService.updateOrder(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        orderService.deleteOrder(id);
        return ResponseEntity.noContent().build();
    }
}
