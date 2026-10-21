package com.beykent.servisrandevu.exception;

import com.beykent.servisrandevu.dto.response.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Tum controller'lar icin merkezi (global) hata yakalayici.
 *
 * <p>Her istisna turunu uygun HTTP durum koduna ve tutarli {@link ErrorResponse}
 * modeline donusturur. Boylece hata bicimi tum API genelinde aynidir ve
 * controller'lar try/catch ile kirlenmez.
 *
 * <p>Guvenlik: beklenmeyen hatalarda istemciye <b>ic ayrinti sizdirilmaz</b> (yalnizca genel mesaj);
 * ayrinti sunucu logunda tutulur. Dogrulama hatalarinda parola alanlarinin degeri yanita yazilmaz.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Kaynak bulunamadi -> 404 Not Found */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), request);
    }

    /** Var olmayan yol (statik kaynak/uc nokta) -> 404 */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "İstenen kaynak bulunamadı.", request);
    }

    /** Benzersizlik ihlali (plaka, e-posta, randevu cakismasi) -> 409 Conflict */
    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ErrorResponse> handleDuplicate(DuplicateResourceException ex, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), request);
    }

    /** Is kurali ihlali (gecersiz durum gecisi vb.) -> 409 Conflict */
    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ErrorResponse> handleBusinessRule(BusinessRuleException ex, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), request);
    }

    /** Baglam geregi gecersiz istek -> 400 Bad Request */
    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ErrorResponse> handleInvalid(InvalidRequestException ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage(), request);
    }

    /** Cok fazla hatali giris -> 429 + Retry-After */
    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<ErrorResponse> handleTooMany(TooManyRequestsException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
                .body(baseBuilder(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage(), request).build());
    }

    // ---------------- Kimlik dogrulama / yetki ----------------

    /** Hesap devre disi -> 403 */
    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<ErrorResponse> handleDisabled(DisabledException ex, HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, ex.getMessage(), request);
    }

    /** Hatali e-posta/parola -> 401 (mesaj servis katmaninda kontrol edilir, ic ayrinti icermez) */
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentials(BadCredentialsException ex, HttpServletRequest request) {
        return build(HttpStatus.UNAUTHORIZED, ex.getMessage(), request);
    }

    /** Oturum yok / gecersiz -> 401 */
    @ExceptionHandler({AuthenticationCredentialsNotFoundException.class, AuthenticationException.class})
    public ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        return build(HttpStatus.UNAUTHORIZED, "Oturum geçersiz veya süresi dolmuş. Lütfen tekrar giriş yapın.", request);
    }

    /** Yetkisiz (rol yetersiz) -> 403. Method guvenligi controller icinde firlattigi icin burada yakalanir. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, "Bu işlem için yetkiniz yok.", request);
    }

    /** Misafir (demo) hesabina kapali islem -> 403; mesaj sabit ve guvenlidir (servis katmaninda yazilir). */
    @ExceptionHandler(DemoRestrictionException.class)
    public ResponseEntity<ErrorResponse> handleDemoRestriction(DemoRestrictionException ex, HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, ex.getMessage(), request);
    }

    /** Gecici parolayla girilmis hesap once parolasini degistirmeli -> 403 (sabit, guvenli mesaj). */
    @ExceptionHandler(PasswordChangeRequiredException.class)
    public ResponseEntity<ErrorResponse> handlePasswordChangeRequired(PasswordChangeRequiredException ex, HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, ex.getMessage(), request);
    }

    // ---------------- Istek hatalari ----------------

    /** Bean Validation (@Valid) hatalari -> 400 Bad Request, alan bazli detayli */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<ErrorResponse.FieldValidationError> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::toFieldError)
                .toList();

        ErrorResponse body = baseBuilder(HttpStatus.BAD_REQUEST, "Doğrulama hatası. Lütfen alanları kontrol edin.", request)
                .validationErrors(fieldErrors)
                .build();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    /** Okunamayan JSON / gecersiz enum degeri -> 400 Bad Request */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleNotReadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "İstek gövdesi okunamadı veya geçersiz değer içeriyor.", request);
    }

    /** Yol/parametre tipi uyumsuzlugu (or. id yerine metin) -> 400 Bad Request */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        String message = "'%s' parametresi için geçersiz değer.".formatted(ex.getName());
        return build(HttpStatus.BAD_REQUEST, message, request);
    }

    /** Zorunlu sorgu parametresi eksik -> 400 */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParam(MissingServletRequestParameterException ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "'%s' parametresi zorunludur.".formatted(ex.getParameterName()), request);
    }

    /** Multipart'ta dosya parcasi eksik -> 400 */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ErrorResponse> handleMissingPart(MissingServletRequestPartException ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "Dosya alanı ('%s') zorunludur.".formatted(ex.getRequestPartName()), request);
    }

    /** Gecersiz siralama alani (?sort=xyz) -> 400 */
    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<ErrorResponse> handleBadSort(PropertyReferenceException ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "Geçersiz sıralama alanı: " + ex.getPropertyName(), request);
    }

    /** Desteklenmeyen HTTP metodu -> 405 */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "Bu uç nokta '%s' metodunu desteklemiyor.".formatted(ex.getMethod()), request);
    }

    /** Desteklenmeyen Content-Type (or. form/text) -> 415 */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleUnsupportedMediaType(HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Desteklenmeyen içerik türü. İstek 'application/json' olmalıdır.", request);
    }

    /** Istemci yalnizca desteklenmeyen bir yanit turu kabul ediyor -> 406 */
    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<ErrorResponse> handleNotAcceptable(HttpMediaTypeNotAcceptableException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_ACCEPTABLE, "İstenen yanıt türü desteklenmiyor. Yanıtlar 'application/json' türündedir.", request);
    }

    /** Yuklenen dosya cok buyuk -> 413 */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUpload(MaxUploadSizeExceededException ex, HttpServletRequest request) {
        return build(HttpStatus.PAYLOAD_TOO_LARGE, "Dosya boyutu çok büyük (en fazla 5 MB).", request);
    }

    // ---------------- Veri katmani ----------------

    /** Veri butunlugu / FK kisiti ihlali (iliskili kayit silme vb.) -> 409 Conflict */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn("Veri butunlugu ihlali: {}", ex.getMostSpecificCause().getMessage());
        return build(HttpStatus.CONFLICT,
                "İşlem veri bütünlüğü kısıtına takıldı. İlişkili kayıtlar nedeniyle tamamlanamadı.", request);
    }

    /** Satir kilidi alinamadi (es zamanli islem) -> 409, istemci tekrar deneyebilir */
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> handleLock(PessimisticLockingFailureException ex, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "Kayıt başka bir işlem tarafından kullanılıyor. Lütfen tekrar deneyin.", request);
    }

    /** Beklenmeyen tum hatalar -> 500. Ayrinti yalnizca logda; istemciye genel mesaj. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Exception ex, HttpServletRequest request) {
        log.error("Beklenmeyen hata: {} {}", request.getMethod(), request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR,
                "Beklenmeyen bir hata oluştu. Lütfen daha sonra tekrar deneyin.", request);
    }

    // ---------------------------------------------------------
    //  Yardimci metotlar
    // ---------------------------------------------------------

    private static ErrorResponse.FieldValidationError toFieldError(FieldError fe) {
        // parola gibi gizli alanlarin reddedilen degeri yanita yazilmaz
        boolean secret = fe.getField().toLowerCase().contains("password");
        return ErrorResponse.FieldValidationError.builder()
                .field(fe.getField())
                .rejectedValue(secret ? null : fe.getRejectedValue())
                .message(fe.getDefaultMessage())
                .build();
    }

    private static ResponseEntity<ErrorResponse> build(HttpStatus status, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(baseBuilder(status, message, request).build());
    }

    private static ErrorResponse.ErrorResponseBuilder baseBuilder(HttpStatus status, String message, HttpServletRequest request) {
        return ErrorResponse.builder()
                .timestamp(LocalDateTime.now())
                .status(status.value())
                .error(status.getReasonPhrase())
                .message(message)
                .path(request.getRequestURI());
    }
}
