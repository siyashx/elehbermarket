package com.codesupreme.elehbermarket.merchant;
import com.codesupreme.elehbermarket.model.product.Product;
import com.codesupreme.elehbermarket.dto.product.ProductDto;
import com.codesupreme.elehbermarket.dao.category.CategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
@Component @RequiredArgsConstructor
public class CatalogEditor {
 private final CategoryRepository categories;
 public void apply(Product p,ProductDto input) {
  p.setName(MerchantAuth.required(input.getName(),200,"Məhsul adı"));
  if(input.getPrice()==null || !Double.isFinite(input.getPrice()) || input.getPrice()<0.01 || input.getPrice()>999999 || Math.abs(input.getPrice()*100-Math.round(input.getPrice()*100))>0.00001)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Qiymət ən çox iki qəpik rəqəmi ilə 0.01–999999 ₼ olmalıdır.");
  p.setPrice(input.getPrice());p.setUnit(MerchantAuth.required(input.getUnit(),100,"Ölçü vahidi"));
  String category=MerchantAuth.required(input.getCategory(),255,"Kateqoriya");
  if(categories.findAll().stream().noneMatch(c->category.equals(c.getName())))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Kateqoriya tapılmadı.");p.setCategory(category);
  String image=input.getImageUrl()==null?"":input.getImageUrl().trim();
  if(image.length()>255 || (!image.isEmpty() && !image.startsWith("https://")))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Şəkil HTTPS ünvanı olmalıdır (ən çox 255 simvol).");
  p.setImageUrl(image);p.setAvailable(!Boolean.FALSE.equals(input.getAvailable()));p.setArchived(Boolean.TRUE.equals(input.getArchived()));
 }
}
