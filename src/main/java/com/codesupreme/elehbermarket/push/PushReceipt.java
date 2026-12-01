package com.codesupreme.elehbermarket.push;
@jakarta.persistence.Entity @jakarta.persistence.Table(name="push_receipts") @lombok.Getter @lombok.Setter @lombok.NoArgsConstructor
public class PushReceipt {
 @jakarta.persistence.Id @jakarta.persistence.Column(length=100) private String id;
 public PushReceipt(String id){this.id=id;}
}
