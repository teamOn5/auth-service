package com.teamon5.auth.adaptor.in.web.docs;

import com.msa.common.web.response.ApiResponse;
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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@SecurityScheme(name = AuthApiExamples.BEARER, type = SecuritySchemeType.HTTP, scheme = "bearer",
        bearerFormat = "JWT", description = "로그인·가입 응답의 accessToken (Bearer 없이 토큰만 넣는다)")
@Tag(name = "인증", description = "회원가입(이메일 인증 → 가입), 로그인, 토큰 재발급, 로그아웃, OTP,"
        + " 아이디 찾기, 비밀번호 재설정·변경, 구글·카카오 로그인 API."
        + " 입력 오류는 400 COMMON4000이고 errors[{field, reason}]에 어긴 항목이 모두 담긴다.")
public interface AuthControllerDocs {

    @Operation(summary = "① 가입 이메일 인증 코드 요청",
            description = "가입할 이메일로 숫자 6자리 코드를 보낸다. 코드는 3분 동안 쓸 수 있고,"
                    + " 같은 이메일로 다시 받으려면 60초를 기다려야 한다. 메일 서버(SPRING_MAIL_HOST)가 설정되지 않은"
                    + " 환경에서는 502 AUTH5021이다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "발송 완료. expiresInSeconds 코드 유효 시간, resendAfterSeconds 재요청 대기 시간"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "이메일 형식 오류(COMMON4000, AUTH4000)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
                    description = "이미 가입된 이메일(AUTH4092), 소셜로 가입한 이메일(구글 AUTH4093, 카카오 AUTH4094). 코드를 보내지 않는다"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429",
                    description = "재요청 대기 시간 전(AUTH4290)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502",
                    description = "메일 발송 실패(AUTH5021)")
    })
    ResponseEntity<ApiResponse<SignUpEmailCodeResponse>> requestSignUpEmailCode(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "코드 요청 (200)", value = AuthApiExamples.EMAIL_CODE),
                    @ExampleObject(name = "이메일 형식 오류 (400 COMMON4000)",
                            value = AuthApiExamples.EMAIL_CODE_INVALID)}))
            SignUpEmailCodeRequest request);

    @Operation(summary = "② 가입 이메일 인증 코드 확인",
            description = "메일로 받은 6자리 코드를 확인하고 verificationToken을 준다."
                    + " 이 토큰을 15분 안에 가입 요청(emailVerificationToken)에 넣는다. 여러 번(기본 5회) 틀리면 코드를 다시 받아야 한다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "확인 완료. verificationToken과 유효 시간(초)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "형식 오류(COMMON4000), 코드 불일치(AUTH4001), 코드 만료(AUTH4002)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "코드를 요청한 적 없는 이메일(AUTH4040)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429",
                    description = "시도 횟수 초과, 코드를 다시 받아야 함(AUTH4291)")
    })
    ResponseEntity<ApiResponse<SignUpEmailVerifyResponse>> verifySignUpEmailCode(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "코드 확인 (code를 메일의 값으로 바꾼다)",
                            value = AuthApiExamples.EMAIL_VERIFY),
                    @ExampleObject(name = "코드 형식 오류 (400 COMMON4000)",
                            value = AuthApiExamples.EMAIL_VERIFY_INVALID_FORMAT)}))
            SignUpEmailVerifyRequest request);

    @Operation(summary = "③ 회원가입",
            description = "계정을 만들고 user-service에 프로필을 연 뒤 토큰을 준다."
                    + " role은 MEMBER(구매자, 기본) 또는 SELLER(판매자)만 고를 수 있다."
                    + " emailVerificationToken은 ② 응답의 verificationToken이고, email은 그때 인증한 주소여야 한다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "가입 완료. accessToken·refreshToken·role"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "입력 규칙 위반(COMMON4000, errors에 항목별 안내),"
                            + " 이메일 인증 안 됨·토큰 만료(AUTH4003)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
                    description = "이미 가입된 아이디(AUTH4090), 이미 쓰는 닉네임(AUTH4091), 이미 가입된 이메일(AUTH4092), 소셜로 가입한 이메일(구글 AUTH4093, 카카오 AUTH4094)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502",
                    description = "계정·프로필 서비스 호출 실패(AUTH5020, AUTH5023)")
    })
    ResponseEntity<ApiResponse<SignUpResponse>> signUp(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "구매자 가입 (MEMBER)", value = AuthApiExamples.SIGN_UP_MEMBER),
                    @ExampleObject(name = "판매자 가입 (SELLER)", value = AuthApiExamples.SIGN_UP_SELLER),
                    @ExampleObject(name = "입력 규칙 위반 (400 COMMON4000, 항목별 안내)",
                            value = AuthApiExamples.SIGN_UP_INVALID)}))
            SignUpRequest request);

    @Operation(summary = "로그인",
            description = "아이디·비밀번호로 로그인하고 토큰을 준다. 다른 API를 부를 때는"
                    + " Authorization: Bearer {accessToken}을 붙인다(Gateway가 확인 후 X-Account-Id로 넘긴다).")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "로그인 성공. accountUuid, 토큰, 토큰 유효 시간(초), role"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "아이디·비밀번호 누락(COMMON4000)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401",
                    description = "아이디 또는 비밀번호 불일치(AUTH4010)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
                    description = "로그인할 수 없는 계정 상태(AUTH4030)")
    })
    ResponseEntity<ApiResponse<TokenResponse>> login(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "구매자 로그인 (가입 예시 계정)", value = AuthApiExamples.LOGIN_MEMBER),
                    @ExampleObject(name = "판매자 로그인 (가입 예시 계정)", value = AuthApiExamples.LOGIN_SELLER),
                    @ExampleObject(name = "비밀번호 불일치 (401 AUTH4010)",
                            value = AuthApiExamples.LOGIN_WRONG_PASSWORD)}))
            LoginRequest request);

    @Operation(summary = "소셜 로그인 (구글·카카오)",
            description = "프론트가 제공자 로그인 화면에서 받은 인가 코드를 보내면 토큰을 준다. 응답 형식은 로그인과 같다."
                    + " 처음 온 사용자는 제공자가 인증한 이메일의 계정이 있으면 연동하고, 없으면 구매자로 자동 가입한다"
                    + "(닉네임 임의 생성, 연락처 없음). 제공자 키가 설정되지 않은 환경에서는 503이다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "로그인 성공. accountUuid, 토큰, 토큰 유효 시간(초), role"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "code 누락(COMMON4000), 인증된 이메일이 없음(AUTH4006)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401",
                    description = "인가 코드가 틀렸거나 만료·사용됨(AUTH4015)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
                    description = "로그인할 수 없는 계정 상태(AUTH4030)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "google, kakao가 아닌 제공자(AUTH4042)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
                    description = "같은 사용자의 첫 로그인이 동시에 처리됨(AUTH4092). 다시 시도한다"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502",
                    description = "제공자 서버 호출 실패(AUTH5025), 프로필 서비스 호출 실패(AUTH5023)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503",
                    description = "제공자 키가 설정되지 않음(AUTH5030)")
    })
    ResponseEntity<ApiResponse<TokenResponse>> socialLogin(
            @Parameter(description = "로그인 제공자", schema = @Schema(allowableValues = {"google", "kakao"}))
            String provider,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples =
                    @ExampleObject(name = "인가 코드 전달 (code를 실제 값으로 바꾼다)",
                            value = AuthApiExamples.SOCIAL_LOGIN)))
            SocialLoginRequest request);

    @Operation(summary = "토큰 재발급",
            description = "refreshToken으로 새 accessToken·refreshToken을 받는다."
                    + " 쓴 refreshToken은 폐기되므로 응답의 새 refreshToken을 저장한다."
                    + " 폐기된 refreshToken을 다시 보내면 그 세션이 끊긴다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "재발급 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "refreshToken 누락(COMMON4000)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401",
                    description = "올바르지 않음(AUTH4012), 만료(AUTH4013), 이미 폐기됨(AUTH4014)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
                    description = "로그인할 수 없는 계정 상태(AUTH4030)")
    })
    ResponseEntity<ApiResponse<TokenResponse>> refresh(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples =
                    @ExampleObject(name = "재발급 (refreshToken을 로그인 응답 값으로 바꾼다)",
                            value = AuthApiExamples.REFRESH)))
            RefreshRequest request);

    @Operation(summary = "로그아웃",
            description = "accessToken의 세션을 끝내고 refreshToken을 폐기한다."
                    + " Swagger에서는 오른쪽 위 Authorize에 accessToken을 넣고 호출한다.",
            security = @SecurityRequirement(name = AuthApiExamples.BEARER))
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "로그아웃 완료"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401",
                    description = "토큰 없음·올바르지 않음(AUTH4011), 만료(AUTH4013), 이미 폐기됨(AUTH4014)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502",
                    description = "토큰 폐기 처리 실패(AUTH5024)")
    })
    ResponseEntity<ApiResponse<Void>> logout(
            @Parameter(hidden = true) String authorization);

    @Operation(summary = "OTP 발송",
            description = "가입된 계정의 이메일로 숫자 코드를 보낸다. purpose는 메일 제목·문구만 바꾼다"
                    + " (SIGN_UP 회원가입, LOGIN 로그인). 가입 전 이메일 인증은 ① 가입 이메일 인증 코드 요청을 쓴다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "발송 완료"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "입력 오류(COMMON4000, AUTH4000)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
                    description = "사용할 수 없는 계정 상태(AUTH4030)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "계정 없음(AUTH4041)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502",
                    description = "메일 발송 실패(AUTH5021), 처리 실패(AUTH5022)")
    })
    ResponseEntity<ApiResponse<Void>> issueOtp(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "로그인 OTP (LOGIN)", value = AuthApiExamples.OTP_LOGIN),
                    @ExampleObject(name = "회원가입 OTP (SIGN_UP)", value = AuthApiExamples.OTP_SIGN_UP)}))
            IssueOtpRequest request);

    @Operation(summary = "OTP 확인",
            description = "OTP 발송 때와 같은 accountUuid·email·purpose와 메일로 받은 코드를 보낸다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "확인 완료"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "입력 오류(COMMON4000, AUTH4000), 코드 불일치(AUTH4001), 코드 만료(AUTH4002)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
                    description = "사용할 수 없는 계정 상태(AUTH4030)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "발송한 OTP 없음(AUTH4040), 계정 없음(AUTH4041)")
    })
    ResponseEntity<ApiResponse<VerifyOtpResponse>> verifyOtp(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples =
                    @ExampleObject(name = "로그인 OTP 확인 (code를 메일의 값으로 바꾼다)",
                            value = AuthApiExamples.OTP_VERIFY_LOGIN)))
            VerifyOtpRequest request);

    @Operation(summary = "아이디 찾기 ① 인증 코드 요청",
            description = "가입할 때 쓴 이메일로 숫자 6자리 코드를 보낸다. 코드 유효 시간·재요청 대기 시간은 가입 인증과 같다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "발송 완료. expiresInSeconds 코드 유효 시간, resendAfterSeconds 재요청 대기 시간"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "이메일 형식 오류(COMMON4000, AUTH4000)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "이 이메일로 가입된 계정 없음(AUTH4041)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
                    description = "소셜로 가입한 이메일(구글 AUTH4093, 카카오 AUTH4094). 소셜 로그인을 쓴다"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429",
                    description = "재요청 대기 시간 전(AUTH4290)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502",
                    description = "메일 발송 실패(AUTH5021)")
    })
    ResponseEntity<ApiResponse<SignUpEmailCodeResponse>> requestFindIdCode(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "코드 요청 (200)", value = AuthApiExamples.RECOVERY_EMAIL_CODE),
                    @ExampleObject(name = "가입되지 않은 이메일 (404 AUTH4041)",
                            value = AuthApiExamples.RECOVERY_EMAIL_UNKNOWN)}))
            AccountEmailCodeRequest request);

    @Operation(summary = "아이디 찾기 ② 코드 확인 후 아이디 조회",
            description = "메일로 받은 코드를 확인하고 마스킹한 로그인 아이디와 가입 시각을 준다."
                    + " 아이디는 앞쪽 절반(최소 2자)만 보인다. 확인한 코드는 다시 쓸 수 없다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "조회 완료. maskedLoginId, joinedAt"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "형식 오류(COMMON4000), 코드 불일치(AUTH4001), 코드 만료(AUTH4002)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "코드를 요청한 적 없음(AUTH4040), 계정 없음(AUTH4041)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429",
                    description = "시도 횟수 초과, 코드를 다시 받아야 함(AUTH4291)")
    })
    ResponseEntity<ApiResponse<FindLoginIdResponse>> findLoginId(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples =
                    @ExampleObject(name = "아이디 조회 (code를 메일의 값으로 바꾼다)",
                            value = AuthApiExamples.RECOVERY_EMAIL_VERIFY)))
            AccountEmailVerifyRequest request);

    @Operation(summary = "비밀번호 재설정 ① 인증 코드 요청",
            description = "로그인하지 않은 상태에서 비밀번호를 잊었을 때 쓴다. 가입할 때 쓴 이메일로 코드를 보낸다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "발송 완료. expiresInSeconds 코드 유효 시간, resendAfterSeconds 재요청 대기 시간"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "이메일 형식 오류(COMMON4000, AUTH4000)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "이 이메일로 가입된 계정 없음(AUTH4041)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
                    description = "소셜로 가입한 이메일(구글 AUTH4093, 카카오 AUTH4094). 소셜 로그인을 쓴다"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429",
                    description = "재요청 대기 시간 전(AUTH4290)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502",
                    description = "메일 발송 실패(AUTH5021)")
    })
    ResponseEntity<ApiResponse<SignUpEmailCodeResponse>> requestPasswordResetCode(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "코드 요청 (200)", value = AuthApiExamples.RECOVERY_EMAIL_CODE),
                    @ExampleObject(name = "가입되지 않은 이메일 (404 AUTH4041)",
                            value = AuthApiExamples.RECOVERY_EMAIL_UNKNOWN)}))
            AccountEmailCodeRequest request);

    @Operation(summary = "비밀번호 재설정 ② 인증 코드 확인",
            description = "메일로 받은 코드를 확인하고 resetToken을 준다. 이 토큰을 15분 안에 ③ 재설정 요청에 넣는다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "확인 완료. resetToken과 유효 시간(초)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "형식 오류(COMMON4000), 코드 불일치(AUTH4001), 코드 만료(AUTH4002)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "코드를 요청한 적 없는 이메일(AUTH4040)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429",
                    description = "시도 횟수 초과, 코드를 다시 받아야 함(AUTH4291)")
    })
    ResponseEntity<ApiResponse<PasswordResetVerifyResponse>> verifyPasswordResetCode(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples =
                    @ExampleObject(name = "코드 확인 (code를 메일의 값으로 바꾼다)",
                            value = AuthApiExamples.RECOVERY_EMAIL_VERIFY)))
            AccountEmailVerifyRequest request);

    @Operation(summary = "비밀번호 재설정 ③ 새 비밀번호 저장",
            description = "resetToken으로 새 비밀번호를 저장한다. 토큰은 한 번만 쓸 수 있다."
                    + " 저장하면 이 계정의 모든 세션이 끊기므로 새 비밀번호로 다시 로그인한다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "재설정 완료"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "비밀번호 규칙 위반(COMMON4000, errors에 항목별 안내),"
                            + " 토큰이 없거나 만료·사용됨·다른 이메일(AUTH4003)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "계정 없음(AUTH4041)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502",
                    description = "계정 서비스 호출 실패(AUTH5020)")
    })
    ResponseEntity<ApiResponse<Void>> resetPassword(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "재설정 (resetToken을 ② 응답 값으로 바꾼다)",
                            value = AuthApiExamples.PASSWORD_RESET),
                    @ExampleObject(name = "비밀번호 규칙 위반 (400 COMMON4000)",
                            value = AuthApiExamples.PASSWORD_RESET_WEAK)}))
            PasswordResetRequest request);

    @Operation(summary = "비밀번호 변경",
            description = "로그인한 상태에서 현재 비밀번호를 확인하고 새 비밀번호로 바꾼다."
                    + " 이 요청을 보낸 세션만 남기고 다른 기기의 세션은 모두 끊는다."
                    + " Swagger에서는 오른쪽 위 Authorize에 accessToken을 넣고 호출한다.",
            security = @SecurityRequirement(name = AuthApiExamples.BEARER))
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "변경 완료"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "입력 오류·비밀번호 규칙 위반(COMMON4000), 현재 비밀번호 불일치(AUTH4004),"
                            + " 새 비밀번호가 현재와 같음(AUTH4005)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401",
                    description = "토큰 없음·올바르지 않음(AUTH4011), 만료(AUTH4013), 이미 폐기됨(AUTH4014)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502",
                    description = "계정 서비스 호출 실패(AUTH5020)")
    })
    ResponseEntity<ApiResponse<Void>> changePassword(
            @Parameter(hidden = true) String authorization,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "변경 (가입 예시 계정)", value = AuthApiExamples.PASSWORD_CHANGE),
                    @ExampleObject(name = "현재 비밀번호 불일치 (400 AUTH4004)",
                            value = AuthApiExamples.PASSWORD_CHANGE_WRONG_CURRENT)}))
            ChangePasswordRequest request);

    @Operation(summary = "내 계정 정보 조회",
            description = "로그인한 본인 계정의 로그인 아이디, 이메일, 가입 시각, 소셜 연동 정보를 준다."
                    + " socialProvider 는 소셜 로그인으로 가입한 계정만 값이 있고,"
                    + " socialProviders 에는 일반 가입 후 연동한 제공자도 들어간다."
                    + " Swagger에서는 오른쪽 위 Authorize에 accessToken을 넣고 호출한다.",
            security = @SecurityRequirement(name = AuthApiExamples.BEARER))
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401",
                    description = "토큰 없음·올바르지 않음(AUTH4011), 만료(AUTH4013), 이미 폐기됨(AUTH4014)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "계정 없음(AUTH4041)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502",
                    description = "계정 서비스 모드에서는 지원하지 않음(AUTH5020)")
    })
    ResponseEntity<ApiResponse<MyAccountResponse>> me(@Parameter(hidden = true) String authorization);

    @Operation(summary = "회원 탈퇴",
            description = "로그인한 본인 계정을 탈퇴시킨다. 모든 기기의 세션을 끊고 access 토큰을 폐기하며,"
                    + " 다른 서비스가 개인정보를 정리하도록 탈퇴 이벤트를 남긴다."
                    + " 탈퇴한 아이디는 다시 쓸 수 없고, 같은 이메일·소셜 계정으로는 새로 가입할 수 있다."
                    + " Swagger에서는 오른쪽 위 Authorize에 accessToken을 넣고 호출한다.",
            security = @SecurityRequirement(name = AuthApiExamples.BEARER))
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "탈퇴 완료"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401",
                    description = "토큰 없음·올바르지 않음(AUTH4011), 만료(AUTH4013), 이미 폐기됨(AUTH4014)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502",
                    description = "계정 서비스 호출 실패(AUTH5020)")
    })
    ResponseEntity<ApiResponse<Void>> withdraw(@Parameter(hidden = true) String authorization);
}
