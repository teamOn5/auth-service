package com.teamon5.auth.adaptor.in.web.validation;

import com.teamon5.auth.adaptor.in.web.dto.SignUpRequest;
import com.teamon5.auth.domain.model.SignUpPolicy;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.List;

public class SignUpRequestValidator implements ConstraintValidator<ValidSignUpRequest, SignUpRequest> {

    @Override
    public boolean isValid(SignUpRequest request, ConstraintValidatorContext context) {
        if (request == null) {
            return true;
        }
        List<SignUpPolicy.Violation> violations = SignUpPolicy.check(request.toPolicyInput());
        if (violations.isEmpty()) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        for (SignUpPolicy.Violation violation : violations) {
            // 메시지에 { } 가 있으면 EL 로 해석되므로 템플릿 이스케이프 없이 쓸 수 있는 문장만 둔다.
            context.buildConstraintViolationWithTemplate(violation.message())
                    .addPropertyNode(violation.field())
                    .addConstraintViolation();
        }
        return false;
    }
}
