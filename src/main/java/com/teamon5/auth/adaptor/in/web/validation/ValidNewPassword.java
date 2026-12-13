package com.teamon5.auth.adaptor.in.web.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 가입과 같은 비밀번호 규칙. 어긴 규칙마다 안내 문구를 하나씩 낸다. */
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = NewPasswordValidator.class)
public @interface ValidNewPassword {

    String message() default "비밀번호 규칙을 지켜 주세요.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
