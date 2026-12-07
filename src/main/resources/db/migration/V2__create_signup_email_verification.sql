-- 가입 전 이메일 소유 확인. 계정이 없을 때 쓰므로 account_uuid 를 두지 않는다.
-- 코드와 가입 토큰은 해시만 저장한다.
CREATE TABLE signup_email_verification (
    id VARCHAR(36) NOT NULL,
    email VARCHAR(254) NOT NULL,
    code_hash VARCHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL,
    failed_attempts INT NOT NULL DEFAULT 0,
    code_expires_at TIMESTAMP NOT NULL,
    token_hash VARCHAR(64) NULL,
    token_expires_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL,
    verified_at TIMESTAMP NULL,
    consumed_at TIMESTAMP NULL,
    PRIMARY KEY (id)
);
CREATE INDEX idx_signup_email_verification_email ON signup_email_verification (email, status, created_at);
CREATE UNIQUE INDEX uk_signup_email_verification_token ON signup_email_verification (token_hash);
