-- 계정 종류. 가입 API 는 MEMBER, SELLER 만 저장한다. 기존 행은 MEMBER 다.
ALTER TABLE buyer_accounts ADD COLUMN account_role VARCHAR(20) NOT NULL DEFAULT 'MEMBER';
