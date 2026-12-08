package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.in.LoginUseCase;
import com.teamon5.auth.application.port.in.SignUpUseCase;
import com.teamon5.auth.application.port.out.AccountRegistrationPort;
import com.teamon5.auth.application.port.out.AccountRegistrationPort.BuyerRegistration;
import com.teamon5.auth.application.port.out.ProfileProvisionPort;
import com.teamon5.auth.application.port.out.ProfileProvisionPort.BuyerProfile;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountRole;
import com.teamon5.auth.domain.model.AccountSnapshot;
import com.teamon5.auth.domain.model.Digests;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class SignUpService implements SignUpUseCase {

    private final AccountRegistrationPort accountRegistrationPort;
    private final ProfileProvisionPort profileProvisionPort;
    private final LoginUseCase loginUseCase;
    private final SignUpVerificationWriter verificationWriter;
    private final Clock clock;

    public SignUpService(
            AccountRegistrationPort accountRegistrationPort,
            ProfileProvisionPort profileProvisionPort,
            LoginUseCase loginUseCase,
            SignUpVerificationWriter verificationWriter,
            Clock clock
    ) {
        this.accountRegistrationPort = accountRegistrationPort;
        this.profileProvisionPort = profileProvisionPort;
        this.loginUseCase = loginUseCase;
        this.verificationWriter = verificationWriter;
        this.clock = clock;
    }

    @Override
    public Result signUp(Command command) {
        validate(command);
        AccountRole role = signUpRole(command.role());
        String email = SignUpEmailVerificationService.normalizeEmail(command.email());
        // 인증된 이메일의 토큰을 먼저 소모해 같은 토큰으로 두 번 가입하지 못하게 한다.
        String verificationId = verificationWriter.consume(
                Digests.sha256(command.emailVerificationToken().trim()), email, Instant.now(clock)
        );
        AccountSnapshot account;
        try {
            account = accountRegistrationPort.register(
                    new BuyerRegistration(command.loginId().trim(), command.rawPassword(), email, role)
            );
        } catch (RuntimeException exception) {
            verificationWriter.release(verificationId);
            throw exception;
        }
        if (!account.allowsPurchase()) {
            throw new BusinessException(AuthErrorCode.ACCOUNT_NOT_ACTIVE, account.status());
        }
        try {
            profileProvisionPort.open(new BuyerProfile(
                    account.accountUuid(),
                    command.nickname().trim(),
                    command.displayName().trim(),
                    command.contact().trim()
            ));
        } catch (RuntimeException exception) {
            accountRegistrationPort.disable(account.accountUuid());
            verificationWriter.release(verificationId);
            if (exception instanceof BusinessException businessException) {
                throw businessException;
            }
            throw new BusinessException(AuthErrorCode.PROFILE_SERVICE_UNAVAILABLE, "profile open failed");
        }
        LoginUseCase.Result login = loginUseCase.login(
                new LoginUseCase.Command(command.loginId().trim(), command.rawPassword())
        );
        return new Result(
                login.accountUuid(),
                login.accessToken(),
                login.refreshToken(),
                login.accessExpiresInSeconds(),
                login.refreshExpiresInSeconds(),
                login.role()
        );
    }

    private static AccountRole signUpRole(String requested) {
        return AccountRole.fromRequest(requested)
                .filter(AccountRole::selfSignUpAllowed)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_REQUEST, "role not allowed for signup"));
    }

    private static void validate(Command command) {
        if (command.loginId() == null || !command.loginId().trim().matches("[A-Za-z0-9._-]{4,50}")) {
            throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "login id format");
        }
        if (command.rawPassword() == null || command.rawPassword().length() < 8 || command.rawPassword().length() > 72) {
            throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "password length");
        }
        String email = command.email() == null ? "" : command.email().trim();
        if (email.length() > 254 || email.contains(" ") || !email.contains("@")) {
            throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "email format");
        }
        if (isBlank(command.emailVerificationToken())) {
            throw new BusinessException(AuthErrorCode.EMAIL_NOT_VERIFIED, "signup token missing");
        }
        if (isBlank(command.nickname()) || isBlank(command.displayName()) || isBlank(command.contact())) {
            throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "profile fields blank");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
