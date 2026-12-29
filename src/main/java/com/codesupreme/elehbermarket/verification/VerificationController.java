package com.codesupreme.elehbermarket.verification;

import com.codesupreme.elehbermarket.dao.courier.CourierRepository;
import com.codesupreme.elehbermarket.dao.order.OrderRepository;
import com.codesupreme.elehbermarket.merchant.AppAuth;
import com.codesupreme.elehbermarket.model.courier.Courier;
import com.codesupreme.elehbermarket.model.order.Order;
import com.codesupreme.elehbermarket.push.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
import java.util.*;

@RestController
@RequestMapping("/api/v9")
@lombok.RequiredArgsConstructor
public class VerificationController {
    private final PrivateImages images;
    private final PushAccess access;
    private final AppAuth auth;
    private final CourierRepository couriers;
    private final OrderRepository orders;
    private final OrderAlerts alerts;
    private final TransactionTemplate tx;
    private static final String SELF="/verification";
    private static final String ADMIN="/admin/couriers/{courierId}/verification";
    public record Review(String status, boolean selfie, boolean front, boolean back) {
        Review(Courier c) {
            this(c.approved()?"APPROVED":c.getVerificationStatus(),c.getSelfieRef()!=null,
                c.getFrontRef()!=null,c.getBackRef()!=null);
        }
    }
    public record Photo(String image) {}
    private static ResponseStatusException missing() {return new ResponseStatusException(NOT_FOUND);}
    private Long target(Long id,HttpServletRequest req) {
        if(id==null) return access.require("COURIER",req).ownerId();
        access.require("ADMIN",req);
        return id;
    }
    private Courier find(Long id) {
        return couriers.findById(id).orElseThrow(VerificationController::missing);
    }
    private Courier lock(Long id) {
        return couriers.lockById(id).orElseThrow(VerificationController::missing);
    }
    private static String ref(Courier c,String slot) {
        return switch(slot) {
            case "selfie" -> c.getSelfieRef();
            case "front" -> c.getFrontRef();
            case "back" -> c.getBackRef();
            default -> throw missing();
        };
    }
    private static void editable(Courier c,boolean admin) {
        if(!admin && (c.approved() || "PENDING".equals(c.getVerificationStatus())))
            throw new ResponseStatusException(CONFLICT,"Sənədlər hazırda dəyişdirilə bilməz.");
    }

    @GetMapping({SELF,ADMIN})
    public Review review(@PathVariable(required=false) Long courierId, HttpServletRequest req) {
        return new Review(find(target(courierId,req)));
    }

    @GetMapping({SELF+"/photo/{slot}",ADMIN+"/photo/{slot}"})
    public Photo preview(@PathVariable(required=false) Long courierId,@PathVariable String slot,HttpServletRequest req) {
        return new Photo(images.read(ref(find(target(courierId,req)),slot)));
    }

    @PostMapping({SELF+"/photo/{slot}",ADMIN+"/photo/{slot}"})
    public Review replace(@PathVariable(required=false) Long courierId,@PathVariable String slot,
                          @RequestBody Photo input,HttpServletRequest req) {
        Long id=target(courierId,req);
        var before=find(id);
        editable(before,courierId!=null);
        String old=ref(before,slot);
        String status=before.getVerificationStatus();
        String value=images.upload(input.image());
        return tx.execute(t -> {
            Courier c=lock(id);
            editable(c,courierId!=null);
            if(!Objects.equals(old,ref(c,slot)) || !Objects.equals(status,c.getVerificationStatus()))
                throw new ResponseStatusException(CONFLICT,"Müraciət dəyişib. Yeniləyin.");
            switch(slot) {
                case "selfie" -> c.setSelfieRef(value);
                case "front" -> c.setFrontRef(value);
                case "back" -> c.setBackRef(value);
            }
            return new Review(couriers.save(c));
        });
    }

    @PostMapping({SELF+"/{action}",ADMIN+"/{action}"})
    public Review change(@PathVariable(required=false) Long courierId,@PathVariable String action,
                         HttpServletRequest req) {
        Long id=target(courierId,req);
        if((courierId==null) != "submit".equals(action)) throw new ResponseStatusException(FORBIDDEN);
        return tx.execute(t -> {
            Courier c=lock(id);
            String status=switch(action) {
                case "submit" -> { editable(c,false); yield "PENDING"; }
                case "approve" -> "APPROVED";
                case "decline" -> "DECLINED";
                case "reset" -> "REQUIRED";
                default -> throw missing();
            };
            if(("PENDING".equals(status)||"APPROVED".equals(status)) && !c.complete())
                throw new ResponseStatusException(CONFLICT,"Hər üç şəkli əlavə edin.");
            if(!"APPROVED".equals(status) && orders.existsByCourierIdAndStatus(id,"DELIVERING"))
                throw new ResponseStatusException(CONFLICT,"Kuryerin aktiv sifarişi var.");
            if("REQUIRED".equals(status)) {
                c.setSelfieRef(null);
                c.setFrontRef(null);
                c.setBackRef(null);
            }
            c.setIsRequest("PENDING".equals(status));
            c.setVerificationStatus(status);
            alerts.verification(id,status);
            return new Review(couriers.save(c));
        });
    }

    @GetMapping("/admin/orders/{id}/receipt")
    public Photo adminReceipt(@PathVariable Long id,HttpServletRequest req) {
        access.require("ADMIN",req);
        return new Photo(images.read(orders.findById(id).orElseThrow(VerificationController::missing).getReceiptRef()));
    }

    @GetMapping("/order/{id}/receipt")
    public Photo receipt(@PathVariable Long id) {
        var s=auth.current();
        Order o=orders.findById(id).orElseThrow(VerificationController::missing);
        if(!s.getOwnerId().equals("CUSTOMER".equals(s.getRole())?o.getCustomerId():o.getCourierId())) throw missing();
        return new Photo(images.read(o.getReceiptRef()));
    }

    private static Order writable(Optional<Order> order,Long who) {
        Order o=order.filter(v->who.equals(v.getCourierId())).orElseThrow(VerificationController::missing);
        if(!"DELIVERING".equals(o.getStatus())) throw new ResponseStatusException(CONFLICT,"Sifariş artıq aktiv deyil.");
        return o;
    }

    @PostMapping("/order/{id}/receipt")
    public Map<String,Boolean> upload(@PathVariable Long id,@RequestBody Photo input,HttpServletRequest req) {
        Long who=access.require("COURIER",req).ownerId();
        writable(orders.findById(id),who);
        String ref=images.upload(input.image());
        return tx.execute(t -> {
            var o=writable(orders.lockById(id),who);
            o.setReceiptRef(ref);
            orders.save(o);
            return Map.of("hasReceipt",true);
        });
    }
}
