-- 아이디 찾기·비밀번호 재설정 이메일 인증도 이 테이블을 쓴다. 기존 행은 모두 가입 인증이다.
ALTER TABLE signup_email_verification ADD COLUMN purpose VARCHAR(20) NOT NULL DEFAULT 'SIGN_UP';
CREATE INDEX idx_signup_email_verification_purpose
    ON signup_email_verification (email, purpose, status, created_at);
