package com.teamon5.auth.adaptor.in.web;

import com.msa.common.web.response.ApiResponse;
import com.msa.common.web.response.ApiResponses;
import com.teamon5.auth.adaptor.in.web.docs.AuthControllerDocs;
import com.teamon5.auth.adaptor.in.web.dto.AccountEmailCodeRequest;
import com.teamon5.auth.adaptor.in.web.dto.AccountEmailVerifyRequest;
import com.teamon5.auth.adaptor.in.web.dto.ChangePasswordRequest;
import com.teamon5.auth.adaptor.in.web.dto.FindLoginIdResponse;
import com.teamon5.auth.adaptor.in.web.dto.IssueOtpRequest;
import com.teamon5.auth.adaptor.in.web.dto.LoginRequest;
import com.teamon5.auth.adaptor.in.web.dto.MyAccountResponse;
import com.teamon5.auth.adaptor.in.web.dto.PasswordResetRequest;
import com.teamon5.auth.adaptor.in.web.dto.PasswordResetVerifyResponse;
import com.teamon5.auth.adaptor.in.web.dto.RefreshRequest;
import com.teamon5.auth.adaptor.in.web.dto.SignUpEmailCodeRequest;
import com.teamon5.auth.adaptor.in.web.dto.SignUpEmailCodeResponse;
import com.teamon5.auth.adaptor.in.web.dto.SignUpEmailVerifyRequest;
import com.teamon5.auth.adaptor.in.web.dto.SignUpEmailVerifyResponse;
import com.teamon5.auth.adaptor.in.web.dto.SignUpRequest;
import com.teamon5.auth.adaptor.in.web.dto.SignUpResponse;
import com.teamon5.auth.adaptor.in.web.dto.SocialLoginRequest;
import com.teamon5.auth.adaptor.in.web.dto.TokenResponse;
import com.teamon5.auth.adaptor.in.web.dto.VerifyOtpRequest;
import com.teamon5.auth.adaptor.in.web.dto.VerifyOtpResponse;
import com.teamon5.auth.application.port.in.AccountRecoveryUseCase;
import com.teamon5.auth.application.port.in.ChangePasswordUseCase;
import com.teamon5.auth.application.port.in.GetMyAccountUseCase;
import com.teamon5.auth.application.port.in.IssueOtpUseCase;
import com.teamon5.auth.application.port.in.LoginUseCase;
import com.teamon5.auth.application.port.in.LogoutUseCase;
import com.teamon5.auth.application.port.in.RefreshTokenUseCase;
import com.teamon5.auth.application.port.in.SignUpEmailVerificationUseCase;
import com.teamon5.auth.application.port.in.SignUpUseCase;
import com.teamon5.auth.application.port.in.SocialLoginUseCase;
import com.teamon5.auth.application.port.in.VerifyOtpUseCase;
import com.teamon5.auth.application.port.in.WithdrawAccountUseCase;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController implements AuthControllerDocs {

    private final SignUpUseCase signUpUseCase;
    private final LoginUseCase loginUseCase;
    private final RefreshTokenUseCase refreshTokenUseCase;
    private final LogoutUseCase logoutUseCase;
    private final IssueOtpUseCase issueOtpUseCase;
    private final VerifyOtpUseCase verifyOtpUseCase;
    private final SignUpEmailVerificationUseCase signUpEmailVerificationUseCase;
    private final AccountRecoveryUseCase accountRecoveryUseCase;
    private final ChangePasswordUseCase changePasswordUseCase;
    private final SocialLoginUseCase socialLoginUseCase;
    private final WithdrawAccountUseCase withdrawAccountUseCase;
    private final GetMyAccountUseCase getMyAccountUseCase;

    public AuthController(
            SignUpUseCase signUpUseCase,
            LoginUseCase loginUseCase,
            RefreshTokenUseCase refreshTokenUseCase,
            LogoutUseCase logoutUseCase,
            IssueOtpUseCase issueOtpUseCase,
            VerifyOtpUseCase verifyOtpUseCase,
            SignUpEmailVerificationUseCase signUpEmailVerificationUseCase,
            AccountRecoveryUseCase accountRecoveryUseCase,
            ChangePasswordUseCase changePasswordUseCase,
            SocialLoginUseCase socialLoginUseCase,
            WithdrawAccountUseCase withdrawAccountUseCase,
            GetMyAccountUseCase getMyAccountUseCase
    ) {
        this.signUpUseCase = signUpUseCase;
        this.loginUseCase = loginUseCase;
        this.refreshTokenUseCase = refreshTokenUseCase;
        this.logoutUseCase = logoutUseCase;
        this.issueOtpUseCase = issueOtpUseCase;
        this.verifyOtpUseCase = verifyOtpUseCase;
        this.signUpEmailVerificationUseCase = signUpEmailVerificationUseCase;
        this.accountRecoveryUseCase = accountRecoveryUseCase;
        this.changePasswordUseCase = changePasswordUseCase;
        this.socialLoginUseCase = socialLoginUseCase;
        this.withdrawAccountUseCase = withdrawAccountUseCase;
        this.getMyAccountUseCase = getMyAccountUseCase;
    }

    @Override
    @PostMapping(value = "/signup/email-code", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<SignUpEmailCodeResponse>> requestSignUpEmailCode(
            @Valid @RequestBody SignUpEmailCodeRequest request
    ) {
        SignUpEmailVerificationUseCase.CodeIssued issued = signUpEmailVerificationUseCase.requestCode(request.email());
        return ApiResponses.ok(new SignUpEmailCodeResponse(issued.expiresInSeconds(), issued.resendAfterSeconds()));
    }

    @Override
    @PostMapping(value = "/signup/email-code/verify", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<SignUpEmailVerifyResponse>> verifySignUpEmailCode(
            @Valid @RequestBody SignUpEmailVerifyRequest request
    ) {
        SignUpEmailVerificationUseCase.Verified verified =
                signUpEmailVerificationUseCase.verifyCode(request.email(), request.code());
        return ApiResponses.ok(new SignUpEmailVerifyResponse(verified.verificationToken(), verified.expiresInSeconds()));
    }

    @Override
    @PostMapping(value = "/signup", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<SignUpResponse>> signUp(@Valid @RequestBody SignUpRequest request) {
        SignUpUseCase.Result result = signUpUseCase.signUp(new SignUpUseCase.Command(
                request.loginId(),
                request.password(),
                request.email(),
                request.nickname(),
                request.displayName(),
                request.contact(),
                request.role(),
                request.emailVerificationToken()
        ));
        return ApiResponses.ok(new SignUpResponse(result.accessToken(), result.refreshToken(), result.role().name()));
    }

    @Override
    @PostMapping(value = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<TokenResponse>> login(@Valid @RequestBody LoginRequest request) {
        LoginUseCase.Result result = loginUseCase.login(
                new LoginUseCase.Command(request.loginId(), request.password())
        );
        return ApiResponses.ok(TokenResponse.from(result));
    }

    @Override
    @PostMapping(value = "/oauth/{provider}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<TokenResponse>> socialLogin(
            @PathVariable("provider") String provider,
            @Valid @RequestBody SocialLoginRequest request
    ) {
        return ApiResponses.ok(TokenResponse.from(
                socialLoginUseCase.login(new SocialLoginUseCase.Command(provider, request.code()))
        ));
    }

    @Override
    @PostMapping(value = "/refresh", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<TokenResponse>> refresh(@Valid @RequestBody RefreshRequest request) {
        RefreshTokenUseCase.Result result = refreshTokenUseCase.refresh(
                new RefreshTokenUseCase.Command(request.refreshToken())
        );
        return ApiResponses.ok(new TokenResponse(
                result.accountUuid(),
                result.accessToken(),
                result.refreshToken(),
                result.accessExpiresInSeconds(),
                result.refreshExpiresInSeconds(),
                result.role().name()
        ));
    }

    @Override
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        logoutUseCase.logout(new LogoutUseCase.Command(bearer(authorization)));
        return ApiResponses.ok();
    }

    @Override
    @PostMapping(value = "/otp", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<Void>> issueOtp(@Valid @RequestBody IssueOtpRequest request) {
        issueOtpUseCase.issue(new IssueOtpUseCase.Command(
                request.accountUuid(), request.email(), request.purpose()
        ));
        return ApiResponses.ok();
    }

    @Override
    @PostMapping(value = "/otp/verify", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<VerifyOtpResponse>> verifyOtp(@Valid @RequestBody VerifyOtpRequest request) {
        VerifyOtpUseCase.Result result = verifyOtpUseCase.verify(new VerifyOtpUseCase.Command(
                request.accountUuid(), request.email(), request.purpose(), request.code()
        ));
        return ApiResponses.ok(new VerifyOtpResponse(result.accountUuid(), result.purpose()));
    }

    @Override
    @PostMapping(value = "/find-id/email-code", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<SignUpEmailCodeResponse>> requestFindIdCode(
            @Valid @RequestBody AccountEmailCodeRequest request
    ) {
        return ApiResponses.ok(codeResponse(accountRecoveryUseCase.requestFindIdCode(request.email())));
    }

    @Override
    @PostMapping(value = "/find-id", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<FindLoginIdResponse>> findLoginId(
            @Valid @RequestBody AccountEmailVerifyRequest request
    ) {
        AccountRecoveryUseCase.FoundLoginId found = accountRecoveryUseCase.findLoginId(request.email(), request.code());
        return ApiResponses.ok(new FindLoginIdResponse(found.maskedLoginId(), found.joinedAt()));
    }

    @Override
    @PostMapping(value = "/password-reset/email-code", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<SignUpEmailCodeResponse>> requestPasswordResetCode(
            @Valid @RequestBody AccountEmailCodeRequest request
    ) {
        return ApiResponses.ok(codeResponse(accountRecoveryUseCase.requestPasswordResetCode(request.email())));
    }

    @Override
    @PostMapping(value = "/password-reset/email-code/verify", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<PasswordResetVerifyResponse>> verifyPasswordResetCode(
            @Valid @RequestBody AccountEmailVerifyRequest request
    ) {
        AccountRecoveryUseCase.ResetVerified verified =
                accountRecoveryUseCase.verifyPasswordResetCode(request.email(), request.code());
        return ApiResponses.ok(new PasswordResetVerifyResponse(verified.resetToken(), verified.expiresInSeconds()));
    }

    @Override
    @PostMapping(value = "/password-reset", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody PasswordResetRequest request) {
        accountRecoveryUseCase.resetPassword(request.email(), request.resetToken(), request.newPassword());
        return ApiResponses.ok();
    }

    @Override
    @PatchMapping(value = "/password", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        changePasswordUseCase.change(new ChangePasswordUseCase.Command(
                bearer(authorization), request.currentPassword(), request.newPassword()
        ));
        return ApiResponses.ok();
    }

    @Override
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<MyAccountResponse>> me(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        return ApiResponses.ok(MyAccountResponse.from(
                getMyAccountUseCase.get(new GetMyAccountUseCase.Query(bearer(authorization)))));
    }

    @Override
    @DeleteMapping("/me")
    public ResponseEntity<ApiResponse<Void>> withdraw(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        withdrawAccountUseCase.withdraw(new WithdrawAccountUseCase.Command(bearer(authorization)));
        return ApiResponses.ok();
    }

    private static SignUpEmailCodeResponse codeResponse(AccountRecoveryUseCase.CodeIssued issued) {
        return new SignUpEmailCodeResponse(issued.expiresInSeconds(), issued.resendAfterSeconds());
    }

    private static String bearer(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return "";
        }
        return authorization.substring("Bearer ".length()).trim();
    }
}
