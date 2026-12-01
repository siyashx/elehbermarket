package com.codesupreme.elehbermarket.api.customer.controller;

import com.codesupreme.elehbermarket.dto.customer.CustomerDto;
import com.codesupreme.elehbermarket.service.inter.customer.CustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v9/customer")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;
    private final com.codesupreme.elehbermarket.merchant.AppAuth appAuth;

    @PostMapping
    public ResponseEntity<CustomerDto> create(@RequestBody CustomerDto dto) {
        dto.setId(null);
        return ResponseEntity.ok(customerService.createCustomer(dto));
    }

    @GetMapping
    public ResponseEntity<List<CustomerDto>> getAll() {
        return ResponseEntity.ok(customerService.getAllCustomers());
    }

    @PostMapping("/login")
    public ResponseEntity<CustomerDto> login(@RequestParam String phone, @RequestParam String password) {
        CustomerDto dto=customerService.login(phone,password);
        if(Boolean.TRUE.equals(dto.getIsDisable()))throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED,"Hesab aktiv deyil.");
        dto.setSessionToken(appAuth.issue("CUSTOMER",dto.getId()));return ResponseEntity.ok(dto);
    }


    @GetMapping("/{id}")
    public ResponseEntity<CustomerDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(customerService.getCustomerById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CustomerDto> update(@PathVariable Long id, @RequestBody CustomerDto dto) {
        return ResponseEntity.ok(customerService.updateCustomer(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        customerService.deleteCustomer(id);
        return ResponseEntity.noContent().build();
    }
}
