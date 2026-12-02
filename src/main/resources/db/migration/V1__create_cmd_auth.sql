CREATE TABLE auth_session (
    id VARCHAR(36) NOT NULL,
    account_uuid VARCHAR(36) NOT NULL,
    access_token_id VARCHAR(36) NOT NULL,
    status VARCHAR(20) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    revoked_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_auth_session_access_token_id UNIQUE (access_token_id)
);

CREATE TABLE refresh_token (
    id VARCHAR(36) NOT NULL,
    session_id VARCHAR(36) NOT NULL,
    account_uuid VARCHAR(36) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    revoked_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_refresh_token_hash UNIQUE (token_hash)
);

CREATE TABLE otp_challenge (
    id VARCHAR(36) NOT NULL,
    account_uuid VARCHAR(36) NOT NULL,
    email VARCHAR(254) NOT NULL,
    purpose VARCHAR(30) NOT NULL,
    code_hash VARCHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL,
    verified_at TIMESTAMP NULL,
    cancelled_at TIMESTAMP NULL,
    PRIMARY KEY (id)
);

CREATE INDEX idx_otp_challenge_lookup ON otp_challenge (account_uuid, email, purpose, status);

CREATE TABLE auth_event (
    id VARCHAR(36) NOT NULL,
    account_uuid VARCHAR(36) NOT NULL,
    event_type VARCHAR(40) NOT NULL,
    reference_id VARCHAR(36) NULL,
    occurred_at TIMESTAMP NOT NULL,
    PRIMARY KEY (id)
);

CREATE TABLE auth_outbox (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_id VARCHAR(36) NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    aggregate_id VARCHAR(36) NOT NULL,
    payload VARCHAR(2000) NOT NULL,
    published BOOLEAN NOT NULL,
    created_at TIMESTAMP NOT NULL,
    published_at TIMESTAMP NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_auth_outbox_event_id UNIQUE (event_id)
);

CREATE INDEX idx_auth_outbox_published ON auth_outbox (published, created_at);
