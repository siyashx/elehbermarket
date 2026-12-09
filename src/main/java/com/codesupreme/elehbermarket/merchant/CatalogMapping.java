package com.codesupreme.elehbermarket.merchant;
import com.codesupreme.elehbermarket.model.product.Product;
import com.codesupreme.elehbermarket.dto.product.ProductDto;
public final class CatalogMapping {
 private CatalogMapping() {}
 public static ProductDto dto(Product p) {
  return ProductDto.builder().id(p.getId()).name(p.getName()).price(p.getPrice()).unit(p.getUnit()).imageUrl(p.getImageUrl()).category(p.getCategory())
   .storeId(p.getStoreId()).storeName(p.getStore()==null?"Ələhbər Market":p.getStore().getName()).storeOpen(p.getStore()==null || p.getStore().isOpen()).available(p.getAvailable()).archived(p.getArchived()).build();
 }
}
