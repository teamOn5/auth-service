-- 구글·카카오 계정과 우리 계정의 연결. 한 제공자 계정은 한 계정에만 붙는다.
CREATE TABLE social_accounts (
    provider VARCHAR(20) NOT NULL,
    provider_user_id VARCHAR(100) NOT NULL,
    account_uuid CHAR(36) NOT NULL,
    -- 이 연결로 계정이 만들어졌는지. TRUE 면 비밀번호 없이 소셜 로그인만 쓰는 계정이다.
    signed_up BOOLEAN NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (provider, provider_user_id)
) ENGINE=InnoDB;
CREATE INDEX idx_social_accounts_account ON social_accounts (account_uuid);
