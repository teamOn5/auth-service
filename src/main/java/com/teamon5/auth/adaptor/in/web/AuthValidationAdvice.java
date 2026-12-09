package com.teamon5.auth.adaptor.in.web;

import com.msa.common.core.error.CommonErrorCode;
import com.msa.common.web.response.ApiResponse;
import com.msa.common.web.response.ApiResponses;
import com.msa.common.web.response.FieldErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 인증 API 입력 오류 응답과 로그.
 * 공통 핸들러는 예외 메시지를 그대로 로그에 남기는데, 거기에는 입력값(비밀번호 포함)이 들어 있다.
 * 여기서는 응답 형식은 공통(COMMON4000 + errors)과 같게 두고, 로그에는 필드와 안내 문구만 남긴다.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = AuthController.class)
public class AuthValidationAdvice {

    private static final Logger log = LoggerFactory.getLogger(AuthValidationAdvice.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handle(MethodArgumentNotValidException exception, HttpServletRequest request) {
        List<FieldError> fieldErrors = exception.getBindingResult().getFieldErrors();
        log.warn("[{}] {} {} - 입력 오류 {}건: {}",
                CommonErrorCode.INVALID_INPUT.code(),
                request.getMethod(),
                request.getRequestURI(),
                fieldErrors.size(),
                fieldErrors.stream()
                        .map(error -> error.getField() + "=" + error.getDefaultMessage())
                        .collect(Collectors.joining(" | ")));
        // FieldErrorResponse 는 password · token 필드 값을 null 로 가린다.
        List<FieldErrorResponse> errors = fieldErrors.stream()
                .map(error -> FieldErrorResponse.of(error.getField(), error.getRejectedValue(), error.getDefaultMessage()))
                .toList();
        return ApiResponses.fail(CommonErrorCode.INVALID_INPUT, errors);
    }
}
