-- 구매자 계정. 인증 세션 스키마와 다른 데이터베이스다.
-- 닉네임, 표시 이름, 연락처, 배송지는 두지 않는다. 그 값은 프로필 서비스가 가진다.

CREATE TABLE buyer_accounts (
    account_uuid CHAR(36) NOT NULL,
    login_id VARCHAR(50) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    email VARCHAR(254) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (account_uuid),
    UNIQUE KEY uk_buyer_accounts_login_id (login_id)
) ENGINE=InnoDB;
