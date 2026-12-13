package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.in.LoginUseCase;
import com.teamon5.auth.application.port.in.SignUpUseCase;
import com.teamon5.auth.application.port.out.AccountRegistrationPort;
import com.teamon5.auth.application.port.out.AccountRegistrationPort.BuyerRegistration;
import com.teamon5.auth.application.port.out.ProfileProvisionPort;
import com.teamon5.auth.application.port.out.ProfileProvisionPort.NewProfile;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountRole;
import com.teamon5.auth.domain.model.AccountSnapshot;
import com.teamon5.auth.domain.model.Digests;
import com.teamon5.auth.domain.model.OtpPurpose;
import com.teamon5.auth.domain.model.SignUpPolicy;
import java.util.List;
import java.util.stream.Collectors;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class SignUpService implements SignUpUseCase {

    private final AccountRegistrationPort accountRegistrationPort;
    private final ProfileProvisionPort profileProvisionPort;
    private final LoginUseCase loginUseCase;
    private final SignUpVerificationWriter verificationWriter;
    private final SocialAccountGuard socialAccountGuard;
    private final Clock clock;

    public SignUpService(
            AccountRegistrationPort accountRegistrationPort,
            ProfileProvisionPort profileProvisionPort,
            LoginUseCase loginUseCase,
            SignUpVerificationWriter verificationWriter,
            SocialAccountGuard socialAccountGuard,
            Clock clock
    ) {
        this.accountRegistrationPort = accountRegistrationPort;
        this.profileProvisionPort = profileProvisionPort;
        this.loginUseCase = loginUseCase;
        this.verificationWriter = verificationWriter;
        this.socialAccountGuard = socialAccountGuard;
        this.clock = clock;
    }

    @Override
    public Result signUp(Command command) {
        validate(command);
        AccountRole role = signUpRole(command.role());
        String email = EmailVerificationCodes.normalizeEmail(command.email());
        // 토큰을 소모하기 전에 막는다. 동시 가입은 계정 저장소의 유니크 제약이 막는다.
        if (accountRegistrationPort.emailRegistered(email)) {
            socialAccountGuard.rejectSocialSignUp(email);
            throw new BusinessException(AuthErrorCode.DUPLICATE_EMAIL, "email in use");
        }
        // 인증된 이메일의 토큰을 먼저 소모해 같은 토큰으로 두 번 가입하지 못하게 한다.
        String verificationId = verificationWriter.consume(
                Digests.sha256(command.emailVerificationToken().trim()), email, OtpPurpose.SIGN_UP, Instant.now(clock)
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
            profileProvisionPort.open(new NewProfile(
                    account.accountUuid(),
                    role,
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

    /** 웹 검증을 거치지 않는 호출도 같은 규칙으로 막는다. 상세(로그용)에는 필드 이름만 남긴다. */
    private static void validate(Command command) {
        List<SignUpPolicy.Violation> violations = SignUpPolicy.check(new SignUpPolicy.Input(
                command.loginId(), command.rawPassword(), command.email(), command.nickname(),
                command.displayName(), command.contact(), command.role(), command.emailVerificationToken()
        ));
        if (violations.isEmpty()) {
            return;
        }
        if (violations.stream().allMatch(v -> v.field().equals("emailVerificationToken"))) {
            throw new BusinessException(AuthErrorCode.EMAIL_NOT_VERIFIED, "signup token missing");
        }
        throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "signup invalid fields: "
                + violations.stream().map(SignUpPolicy.Violation::field).distinct().collect(Collectors.joining(",")));
    }
}
