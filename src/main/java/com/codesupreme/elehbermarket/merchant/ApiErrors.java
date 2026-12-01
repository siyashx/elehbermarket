package com.codesupreme.elehbermarket.merchant;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import java.util.Map;
@RestControllerAdvice
public class ApiErrors {
 @ExceptionHandler(DataIntegrityViolationException.class) public ResponseEntity<?> conflict(DataIntegrityViolationException ex){return ResponseEntity.status(409).body(Map.of("message","Məlumat artıq mövcuddur və ya başqa qeydlərlə əlaqəlidir."));}
 @ExceptionHandler(MaxUploadSizeExceededException.class) public ResponseEntity<?> large(MaxUploadSizeExceededException ex){return ResponseEntity.status(413).body(Map.of("message","Şəkil ən çox 5 MB olmalıdır."));}
}
