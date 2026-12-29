package com.codesupreme.elehbermarket.service.impl.customer;

import com.codesupreme.elehbermarket.dao.customer.CustomerRepository;
import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.codesupreme.elehbermarket.dto.customer.CustomerDto;
import com.codesupreme.elehbermarket.model.customer.Customer;
import com.codesupreme.elehbermarket.service.inter.customer.CustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CustomerServiceImpl implements CustomerService {

    private final CustomerRepository customerRepository;
    private final OrderRepository orders;
    private final com.codesupreme.elehbermarket.merchant.AppSessionRepository sessions;
    private final com.codesupreme.elehbermarket.push.PushDeviceRepository devices;

    private CustomerDto toDto(Customer customer) {
        return CustomerDto.builder()
                .id(customer.getId())
                .fullName(customer.getFullName())
                .phone(customer.getPhone())
                .imageUrl(customer.getImageUrl())
                .password(customer.getPassword())
                .address(customer.getAddress())
                .isDisable(customer.getIsDisable())
                .createdAt(customer.getCreatedAt())
                .build();
    }

    private Customer toEntity(CustomerDto dto) {
        return Customer.builder()
                .id(dto.getId())
                .fullName(dto.getFullName())
                .phone(dto.getPhone())
                .imageUrl(dto.getImageUrl())
                .password(dto.getPassword())
                .address(dto.getAddress())
                .isDisable(dto.getIsDisable())
                .build();
    }

    @Override
    public CustomerDto createCustomer(CustomerDto dto) {
        if (dto.getPhone()==null || !dto.getPhone().matches("0[0-9]{9}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Telefon nömrəsini yoxlayın.");
        if (customerRepository.existsByPhone(dto.getPhone()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Bu nömrə artıq qeydiyyatdan keçib.");
        dto.setIsDisable(false);
        return toDto(customerRepository.save(toEntity(dto)));
    }

    @Override
    public CustomerDto getCustomerById(Long id) {
        return customerRepository.findById(id).map(this::toDto).orElse(null);
    }

    @Override
    public CustomerDto login(String phone, String password) {
        Customer customer = customerRepository.findByPhoneAndPassword(phone, password)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED,"Telefon və ya şifrə yanlışdır."));
        return toDto(customer);
    }


    @Override
    public List<CustomerDto> getAllCustomers() {
        return customerRepository.findAll().stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CustomerDto updateCustomer(Long id, CustomerDto dto) {
        return customerRepository.lockById(id).map(customer -> {
            if (Boolean.TRUE.equals(dto.getIsDisable()) &&
                    orders.existsByCustomerIdAndStatusIn(id, List.of("CONFIRMED", "DELIVERING"))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Profili silməzdən əvvəl aktiv sifarişinizi ləğv edin və ya çatdırılmasını gözləyin.");
            }
            if (Boolean.TRUE.equals(dto.getIsDisable())) {
                customer.setIsDisable(true);
                devices.deleteByRoleAndOwnerId("CUSTOMER",id);
                sessions.deleteByRoleAndOwnerId("CUSTOMER",id);
                customerRepository.save(customer);
                return CustomerDto.builder().id(id).isDisable(true).build();
            }
            if (Boolean.TRUE.equals(customer.getIsDisable())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            customer.setFullName(dto.getFullName());
            customer.setPhone(dto.getPhone());
            customer.setImageUrl(dto.getImageUrl());
            if(dto.getPassword()!=null && !dto.getPassword().isEmpty()) customer.setPassword(dto.getPassword());
            customer.setAddress(dto.getAddress());
            return toDto(customerRepository.save(customer));
        }).orElse(null);
    }

    @Override
    @Transactional
    public void deleteCustomer(Long id) {
        updateCustomer(id,CustomerDto.builder().isDisable(true).build());
    }
}
