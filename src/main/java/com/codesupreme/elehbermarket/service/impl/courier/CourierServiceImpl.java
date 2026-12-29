package com.codesupreme.elehbermarket.service.impl.courier;

import com.codesupreme.elehbermarket.dao.courier.CourierRepository;
import com.codesupreme.elehbermarket.dto.courier.CourierDto;
import com.codesupreme.elehbermarket.model.courier.Courier;
import com.codesupreme.elehbermarket.service.inter.courier.CourierService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CourierServiceImpl implements CourierService {

    private final CourierRepository courierRepository;
    private final com.codesupreme.elehbermarket.merchant.CourierAccountDeletion deactivate;

    private CourierDto toDto(Courier courier) {
        return CourierDto.builder()
                .id(courier.getId())
                .fullName(courier.getFullName())
                .phone(courier.getPhone())
                .imageUrl(courier.getImageUrl())
                .password(courier.getPassword())
                .isRequest(courier.getIsRequest())
                .verificationStatus(courier.approved() ? "APPROVED" : courier.getVerificationStatus())
                .isDisable(courier.getIsDisable())
                .createdAt(courier.getCreatedAt())
                .build();
    }

    private Courier toEntity(CourierDto dto) {
        return Courier.builder()
                .fullName(dto.getFullName())
                .phone(dto.getPhone())
                .imageUrl(dto.getImageUrl())
                .password(dto.getPassword())
                .isRequest(false)
                .verificationStatus("REQUIRED")
                .isDisable(false)
                .build();
    }

    @Override
    public CourierDto createCourier(CourierDto dto) {
        if (dto.getPhone() == null || !dto.getPhone().matches("0[0-9]{9}") ||
                dto.getFullName() == null || dto.getFullName().isBlank() ||
                dto.getPassword() == null || dto.getPassword().isBlank()) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Ad, telefon və şifrəni yoxlayın.");
        }
        if (courierRepository.existsByPhone(dto.getPhone())) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT, "Bu nömrə artıq qeydiyyatdan keçib.");
        }
        return toDto(courierRepository.save(toEntity(dto)));
    }

    @Override
    public CourierDto getCourierById(Long id) {
        return courierRepository.findById(id).map(this::toDto).orElse(null);
    }

    @Override
    public CourierDto login(String phone, String password) {
        Courier courier = courierRepository.findByPhoneAndPassword(phone, password)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED,"Telefon və ya şifrə yanlışdır."));
        return toDto(courier);
    }


    @Override
    public List<CourierDto> getAllCouriers() {
        return courierRepository.findAll().stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public CourierDto updateCourier(Long id, CourierDto dto) {
        return courierRepository.lockById(id).map(courier -> {
            if (Boolean.TRUE.equals(courier.getIsDisable()))
                throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
            courier.setFullName(dto.getFullName());
            courier.setPhone(dto.getPhone());
            courier.setImageUrl(dto.getImageUrl());
            if(dto.getPassword()!=null && !dto.getPassword().isEmpty()) courier.setPassword(dto.getPassword());
            // Verification state is changed only through the review endpoints.
            return toDto(courierRepository.save(courier));
        }).orElse(null);
    }

    @Override
    public void deleteCourier(Long id) {
        deactivate.delete(id);
    }
}
