package com.teamon5.auth.adaptor.in.web.validation;

import com.teamon5.auth.domain.model.SignUpPolicy;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.List;

public class NewPasswordValidator implements ConstraintValidator<ValidNewPassword, String> {

    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
        List<SignUpPolicy.Violation> violations = SignUpPolicy.checkPassword("newPassword", password);
        if (violations.isEmpty()) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        for (SignUpPolicy.Violation violation : violations) {
            context.buildConstraintViolationWithTemplate(violation.message()).addConstraintViolation();
        }
        return false;
    }
}
