-- 사용 중(ACTIVE)인 계정끼리만 이메일이 겹치지 않게 한다.
-- 가입 실패로 비활성(DISABLED)이 된 계정의 이메일은 다시 가입할 수 있어야 하므로,
-- ACTIVE 일 때만 값을 가지는 생성 컬럼에 유니크 인덱스를 건다(NULL 은 중복 허용).
-- 생성 컬럼은 MySQL 기본(VIRTUAL)이다. InnoDB 는 VIRTUAL 컬럼에도 보조 인덱스를 만든다. H2 테스트와 같은 문법을 쓴다.
-- 이미 같은 이메일의 ACTIVE 계정이 둘 이상 있으면 이 마이그레이션은 실패한다. 먼저 정리해야 한다.
ALTER TABLE buyer_accounts
    ADD COLUMN active_email VARCHAR(254)
        GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN LOWER(email) END);
CREATE UNIQUE INDEX uk_buyer_accounts_active_email ON buyer_accounts (active_email);
