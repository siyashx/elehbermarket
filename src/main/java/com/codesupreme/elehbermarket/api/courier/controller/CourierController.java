package com.codesupreme.elehbermarket.api.courier.controller;

import com.codesupreme.elehbermarket.dto.courier.CourierDto;
import com.codesupreme.elehbermarket.service.inter.courier.CourierService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v9/courier")
@RequiredArgsConstructor
public class CourierController {

    private final CourierService courierService;
    private final com.codesupreme.elehbermarket.merchant.AppAuth appAuth;
    private final com.codesupreme.elehbermarket.merchant.CourierAccountDeletion accountDeletion;

    @PostMapping
    public ResponseEntity<CourierDto> create(@RequestBody CourierDto dto) {
        dto.setId(null);
        return ResponseEntity.ok(courierService.createCourier(dto));
    }

    @PostMapping("/login")
    public ResponseEntity<CourierDto> login(@RequestParam String phone, @RequestParam String password) {
        CourierDto dto=courierService.login(phone,password);
        if(Boolean.TRUE.equals(dto.getIsDisable()))throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED,"Hesab aktiv deyil.");
        dto.setSessionToken(appAuth.issue("COURIER",dto.getId()));return ResponseEntity.ok(dto);
    }


    @GetMapping
    public ResponseEntity<List<CourierDto>> getAll() {
        return ResponseEntity.ok(courierService.getAllCouriers());
    }

    @GetMapping("/{id}")
    public ResponseEntity<CourierDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(courierService.getCourierById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CourierDto> update(@PathVariable Long id, @RequestBody CourierDto dto) {
        // Released clients send this self-authenticated request from "Profili sil".
        if (Boolean.TRUE.equals(dto.getIsDisable())) {
            accountDeletion.delete(id);
            return ResponseEntity.ok(CourierDto.builder().id(id).isDisable(true).build());
        }
        return ResponseEntity.ok(courierService.updateCourier(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        courierService.deleteCourier(id);
        return ResponseEntity.noContent().build();
    }
}
