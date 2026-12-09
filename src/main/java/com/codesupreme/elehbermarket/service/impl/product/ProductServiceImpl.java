package com.codesupreme.elehbermarket.service.impl.product;
import com.codesupreme.elehbermarket.dao.product.ProductRepository;
import com.codesupreme.elehbermarket.dto.product.ProductDto;
import com.codesupreme.elehbermarket.service.inter.product.ProductService;
import com.codesupreme.elehbermarket.merchant.CatalogMapping;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
@Service @RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {
 private final ProductRepository products;
 private ResponseStatusException forbidden(){return new ResponseStatusException(HttpStatus.FORBIDDEN,"Məhsulları mağaza hesabından idarə edin.");}
 public ProductDto createProduct(ProductDto dto){throw forbidden();}
 public ProductDto updateProduct(Long id,ProductDto dto){throw forbidden();}
 public void deleteProduct(Long id){throw forbidden();}
 public List<ProductDto> getAllProducts(){return products.findAll().stream().filter(p->!Boolean.TRUE.equals(p.getArchived()) && !Boolean.FALSE.equals(p.getAvailable()) && (p.getStore()==null || !p.getStore().isDisabled())).map(CatalogMapping::dto).toList();}
 public ProductDto getProductById(Long id){return products.findById(id).filter(p->!Boolean.TRUE.equals(p.getArchived()) && !Boolean.FALSE.equals(p.getAvailable()) && (p.getStore()==null || !p.getStore().isDisabled())).map(CatalogMapping::dto).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Məhsul tapılmadı."));}
}
