package com.codesupreme.elehbermarket.merchant;

import com.codesupreme.elehbermarket.dao.courier.CourierRepository;
import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import com.codesupreme.elehbermarket.push.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class CourierAccountDeletion {
    private final CourierRepository couriers;
    private final OrderRepository orders;
    private final AppSessionRepository sessions;
    private final PushDeviceRepository devices;

    @Transactional
    public void delete(Long id) {
        var courier = couriers.lockById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (orders.existsByCourierIdAndStatus(id,"DELIVERING")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Hesabı silməzdən əvvəl aktiv çatdırılmanı tamamlayın.");
        }

        // Preserve the profile and order relationships for administrator recovery.
        courier.setIsDisable(true);
        couriers.save(courier);
        devices.deleteByRoleAndOwnerId("COURIER", id);
        sessions.deleteByRoleAndOwnerId("COURIER", id);
    }
}
