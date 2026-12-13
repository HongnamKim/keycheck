-- 부품 가격 상품 사진: 수집 CSV의 사진 주소와 R2에 올린 축소본

-- 몰의 대표 사진 주소. 수집 CSV에 없으면 NULL.
ALTER TABLE shop_listing ADD COLUMN image_url TEXT;
-- R2에 올린 축소본 객체 이름. 아직 만들지 않았으면 NULL.
ALTER TABLE shop_listing ADD COLUMN image_key VARCHAR(100);
-- 축소본을 만들지 못한 횟수
ALTER TABLE shop_listing ADD COLUMN image_failures INTEGER NOT NULL DEFAULT 0;
