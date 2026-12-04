package com.codesupreme.elehbermarket.merchant;

import com.codesupreme.elehbermarket.dao.courier.CourierRepository;
import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import com.codesupreme.elehbermarket.push.MarketAlertRepository;
import com.codesupreme.elehbermarket.push.PushDeviceRepository;
import com.codesupreme.elehbermarket.push.PushReceiptRepository;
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
    private final MarketAlertRepository alerts;
    private final PushReceiptRepository receipts;

    @Transactional
    public void delete(Long id) {
        var courier = couriers.lockById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var history = orders.findByCourierId(id);
        if (history.stream().anyMatch(o -> "DELIVERING".equals(o.getStatus()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Hesabı silməzdən əvvəl aktiv çatdırılmanı tamamlayın.");
        }

        // Retain customer transaction records without identifying the deleted courier.
        history.forEach(o -> o.setCourierId(null));
        orders.saveAll(history);
        var inbox = alerts.findByRoleAndOwnerId("COURIER", id);
        inbox.forEach(a -> receipts.deleteByIdStartingWith(a.getId() + ":"));
        alerts.deleteAll(inbox);
        devices.deleteByRoleAndOwnerId("COURIER", id);
        sessions.deleteByRoleAndOwnerId("COURIER", id);
        couriers.delete(courier);
    }
}
