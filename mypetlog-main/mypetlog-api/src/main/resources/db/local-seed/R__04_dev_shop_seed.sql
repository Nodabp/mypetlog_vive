-- Local development seed for the entire shop domain (19 shop_* tables).
-- Loaded ONLY in the "local" profile via classpath:db/local-seed (runs after R__01 users and R__02 vendors).
-- Ordering guarantees:
--   1) shop_categories: parent categories inserted before child categories (self-FK).
--   2) shop_coupon_issues (order_id = NULL) -> shop_orders -> UPDATE shop_coupon_issues.order_id (circular FK).
--   3) Order totals strictly satisfy: totalAmount = originalAmount - (itemDiscount + couponDiscount + usedPoint).
--   4) shop_payment_logs uses synthetic transaction IDs & JSON summary compatible with ShopOrderIds (no real PG keys).
--   5) shop_points: 1 row per user matching SUM(EARN) - SUM(USE) - SUM(EXPIRE).
--   6) shop_reviews: 1 row per DELIVERED order_item.
-- Idempotent: every statement skips rows that already exist by natural key.

-- 1-A. Shop categories - parent categories (3 rows)
insert into shop_categories (name, description, active, parent_id, created_at, updated_at)
select c.name, c.description, 1, null, now(6), now(6)
from (
    select '사료' as name, '반려동물 주식 사료 대분류' as description
    union all select '간식', '반려동물 간식·덴탈케어 대분류'
    union all select '용품', '리빙·매트·장난감·스크래처 대분류'
) c
where not exists (select 1 from shop_categories x where x.name = c.name and x.parent_id is null);

-- 1-B. Shop categories - child categories referencing parent_id (4 rows)
insert into shop_categories (name, description, active, parent_id, created_at, updated_at)
select c.name, c.description, 1, p.id, now(6), now(6)
from (
    select '사료' as parent_name, '강아지 사료' as name, '소형·대형견용 건식·동결건조 사료' as description
    union all select '사료', '고양이 사료', '전연령·헤어볼 케어 묘용 사료'
    union all select '간식', '강아지 간식', '저키·덴탈껌·영양 간식'
    union all select '용품', '리빙·매트·장난감', '관절매트·스크래처·생활 용품'
) c
join shop_categories p on p.name = c.parent_name and p.parent_id is null and p.deleted_at is null
where not exists (select 1 from shop_categories x where x.name = c.name and x.parent_id = p.id);

-- 2. Shop products (6 rows; linked to child categories and R__02 vendors; thumbs via ${seed_public_base})
insert into shop_products (
    category_id, vendor_id, name, description, amount, currency, stock, active, thumbnail_url, created_at, updated_at
)
select sc.id, v.id, p.name, p.description, p.amount, 'KRW', p.stock, 1, p.thumbnail_url, now(6), now(6)
from (
    select '강아지 사료' as cat, 'happy-shop@example.com' as vendor_email,
           '예시 연어 동결건조 사료 1.5kg' as name,
           '피부·피모 관리를 고려한 연어 베이스 테스트용 가상 사료입니다.' as description,
           28000 as amount, 45 as stock, '${seed_public_base}/seed/shop/thumbs/shop-salmon-feed.jpg' as thumbnail_url
    union all select '고양이 사료', 'happy-shop@example.com',
           '예시 고양이 헤어볼 케어 사료 1.2kg',
           '실내묘 소화·헤어볼 관리를 위한 테스트용 가상 사료입니다.',
           24000, 38, '${seed_public_base}/seed/shop/thumbs/shop-cat-hairball.jpg'
    union all select '강아지 간식', 'happy-shop@example.com',
           '예시 닭가슴살 저키 간식 300g',
           '단일 원료 저온건조 테스트용 가상 간식입니다.',
           12000, 80, '${seed_public_base}/seed/shop/thumbs/shop-chicken-jerky.jpg'
    union all select '강아지 간식', 'pogeun-living@example.com',
           '예시 치석 관리 덴탈껌 20개입',
           '소형견 치아 세정 보조 테스트용 가상 덴탈껌입니다.',
           15000, 60, '${seed_public_base}/seed/shop/thumbs/shop-dental-chew.jpg'
    union all select '리빙·매트·장난감', 'pogeun-living@example.com',
           '예시 미끄럼방지 관절매트 4장',
           '실내 슬개골·척추 부담을 줄여주는 논슬립 테스트용 가상 매트입니다.',
           48000, 25, '${seed_public_base}/seed/shop/thumbs/shop-joint-mat.jpg'
    union all select '리빙·매트·장난감', 'pogeun-living@example.com',
           '예시 고양이 원목 스크래처 하우스',
           '교체형 골판지 패드가 포함된 테스트용 가상 스크래처 하우스입니다.',
           36000, 20, '${seed_public_base}/seed/shop/thumbs/shop-cat-scratcher.jpg'
) p
join shop_categories sc on sc.name = p.cat and sc.parent_id is not null and sc.deleted_at is null
join vendor v on v.email = p.vendor_email and v.deleted_at is null
where not exists (select 1 from shop_products x where x.name = p.name and x.vendor_id = v.id);

update shop_products sp
join (
    select '예시 연어 동결건조 사료 1.5kg' as name, '${seed_public_base}/seed/shop/thumbs/shop-salmon-feed.jpg' as url
    union all select '예시 고양이 헤어볼 케어 사료 1.2kg', '${seed_public_base}/seed/shop/thumbs/shop-cat-hairball.jpg'
    union all select '예시 닭가슴살 저키 간식 300g', '${seed_public_base}/seed/shop/thumbs/shop-chicken-jerky.jpg'
    union all select '예시 치석 관리 덴탈껌 20개입', '${seed_public_base}/seed/shop/thumbs/shop-dental-chew.jpg'
    union all select '예시 미끄럼방지 관절매트 4장', '${seed_public_base}/seed/shop/thumbs/shop-joint-mat.jpg'
    union all select '예시 고양이 원목 스크래처 하우스', '${seed_public_base}/seed/shop/thumbs/shop-cat-scratcher.jpg'
) img on img.name = sp.name
set sp.thumbnail_url = img.url
where sp.thumbnail_url is null or sp.thumbnail_url like 'https://example.invalid/%';

-- 3. Shop product images (6 rows; full public URLs via ${seed_public_base})
delete from shop_product_images where image_url like 'https://example.invalid/shop/%';

insert into shop_product_images (product_id, image_url, is_main, created_at, updated_at)
select sp.id, img.image_url, img.is_main, now(6), now(6)
from (
    select '예시 연어 동결건조 사료 1.5kg' as product_name, '${seed_public_base}/seed/shop/shop-salmon-feed.jpg' as image_url, 1 as is_main
    union all select '예시 고양이 헤어볼 케어 사료 1.2kg', '${seed_public_base}/seed/shop/shop-cat-hairball.jpg', 1
    union all select '예시 닭가슴살 저키 간식 300g', '${seed_public_base}/seed/shop/shop-chicken-jerky.jpg', 1
    union all select '예시 치석 관리 덴탈껌 20개입', '${seed_public_base}/seed/shop/shop-dental-chew.jpg', 1
    union all select '예시 미끄럼방지 관절매트 4장', '${seed_public_base}/seed/shop/shop-joint-mat.jpg', 1
    union all select '예시 고양이 원목 스크래처 하우스', '${seed_public_base}/seed/shop/shop-cat-scratcher.jpg', 1
) img
join shop_products sp on sp.name = img.product_name and sp.deleted_at is null
where not exists (
    select 1 from shop_product_images x where x.product_id = sp.id and x.image_url = img.image_url
);

-- 4. Shop product options (6 rows)
insert into shop_product_options (product_id, name, amount, currency, stock, active, created_at, updated_at)
select sp.id, o.name, o.amount, 'KRW', o.stock, 1, now(6), now(6)
from (
    select '예시 연어 동결건조 사료 1.5kg' as product_name, '기본 1.5kg' as name, 0 as amount, 30 as stock
    union all select '예시 연어 동결건조 사료 1.5kg', '대용량 3kg', 20000, 15
    union all select '예시 고양이 헤어볼 케어 사료 1.2kg', '기본 1.2kg', 0, 38
    union all select '예시 닭가슴살 저키 간식 300g', '오리지널 300g', 0, 50
    union all select '예시 닭가슴살 저키 간식 300g', '대용량 600g', 10000, 30
    union all select '예시 미끄럼방지 관절매트 4장', '베이지 4장', 0, 25
) o
join shop_products sp on sp.name = o.product_name and sp.deleted_at is null
where not exists (
    select 1 from shop_product_options x where x.product_id = sp.id and x.name = o.name
);

-- 5. Shop cart items (4 rows)
insert into shop_cart_items (user_id, product_id, option_id, quantity, created_at, updated_at)
select u.id, sp.id, opt.id, c.qty, now(6), now(6)
from (
    select 'minji.kim@example.com' as email, '예시 연어 동결건조 사료 1.5kg' as product_name, '대용량 3kg' as opt_name, 1 as qty
    union all select 'junho.park@example.com', '예시 닭가슴살 저키 간식 300g', '오리지널 300g', 2
    union all select 'seoyeon.lee@example.com', '예시 고양이 헤어볼 케어 사료 1.2kg', '기본 1.2kg', 1
    union all select 'haeun.jung@example.com', '예시 미끄럼방지 관절매트 4장', '베이지 4장', 1
) c
join users u on u.email = c.email and u.deleted_at is null
join shop_products sp on sp.name = c.product_name and sp.deleted_at is null
left join shop_product_options opt on opt.product_id = sp.id and opt.name = c.opt_name and opt.deleted_at is null
where not exists (
    select 1 from shop_cart_items x
    where x.user_id = u.id and x.product_id = sp.id and (x.option_id <=> opt.id)
);

-- 6. Shop coupons (4 rows)
insert into shop_coupons (
    code, name, discount_type, amount, currency, min_order_amount, valid_from, valid_to, active, created_at, updated_at
)
select c.code, c.name, c.discount_type, c.amount, 'KRW', c.min_order_amount, c.valid_from, c.valid_to, c.active, now(6), now(6)
from (
    select 'DEV-WELCOME-3000' as code, '로컬 첫 주문 3,000원 할인 쿠폰' as name, 'FIXED' as discount_type,
           3000 as amount, 20000 as min_order_amount,
           timestamp '2026-01-01 00:00:00' as valid_from, timestamp '2027-12-31 23:59:59' as valid_to, 1 as active
    union all select 'DEV-SPRING-10P', '로컬 시즌 10% 할인 쿠폰', 'PERCENT',
           10, 30000,
           timestamp '2026-01-01 00:00:00', timestamp '2027-12-31 23:59:59', 1
    union all select 'DEV-CARE-5000', '로컬 펫케어 5,000원 할인 쿠폰', 'FIXED',
           5000, 40000,
           timestamp '2026-01-01 00:00:00', timestamp '2027-12-31 23:59:59', 1
    union all select 'DEV-EXPIRED-2000', '로컬 만료 쿠폰(비활성 테스트용)', 'FIXED',
           2000, 10000,
           timestamp '2025-01-01 00:00:00', timestamp '2025-12-31 23:59:59', 0
) c
where not exists (select 1 from shop_coupons x where x.code = c.code);

-- 7. Shop discount policies (3 rows)
insert into shop_discount_policies (
    name, discount_type, amount, currency, priority, reusable, start_at, end_at, active, created_at, updated_at
)
select dp.name, dp.discount_type, dp.amount, 'KRW', dp.priority, dp.reusable, dp.start_at, dp.end_at, 1, now(6), now(6)
from (
    select '[시드] 연어 사료 2,000원 즉시할인' as name, 'FIXED' as discount_type, 2000 as amount,
           1 as priority, 1 as reusable,
           timestamp '2026-01-01 00:00:00' as start_at, timestamp '2027-12-31 23:59:59' as end_at
    union all select '[시드] 고양이 사료 카테고리 10% 할인', 'PERCENT', 10,
           2, 1,
           timestamp '2026-01-01 00:00:00', timestamp '2027-12-31 23:59:59'
    union all select '[시드] 간식 카테고리 1,000원 할인', 'FIXED', 1000,
           3, 1,
           timestamp '2026-01-01 00:00:00', timestamp '2027-12-31 23:59:59'
) dp
where not exists (select 1 from shop_discount_policies x where x.name = dp.name);

-- 8. Shop discount policy categories (3 rows; composite PK category_id, policy_id)
insert into shop_discount_policy_categories (category_id, policy_id)
select sc.id, dp.id
from (
    select '고양이 사료' as cat_name, '[시드] 고양이 사료 카테고리 10% 할인' as policy_name
    union all select '강아지 간식', '[시드] 간식 카테고리 1,000원 할인'
    union all select '강아지 사료', '[시드] 연어 사료 2,000원 즉시할인'
) m
join shop_categories sc on sc.name = m.cat_name and sc.parent_id is not null and sc.deleted_at is null
join shop_discount_policies dp on dp.name = m.policy_name and dp.deleted_at is null
where not exists (
    select 1 from shop_discount_policy_categories x where x.category_id = sc.id and x.policy_id = dp.id
);

-- 9. Shop discount policy products (3 rows; composite PK policy_id, product_id)
insert into shop_discount_policy_products (policy_id, product_id)
select dp.id, sp.id
from (
    select '[시드] 연어 사료 2,000원 즉시할인' as policy_name, '예시 연어 동결건조 사료 1.5kg' as product_name
    union all select '[시드] 고양이 사료 카테고리 10% 할인', '예시 고양이 헤어볼 케어 사료 1.2kg'
    union all select '[시드] 간식 카테고리 1,000원 할인', '예시 닭가슴살 저키 간식 300g'
) m
join shop_discount_policies dp on dp.name = m.policy_name and dp.deleted_at is null
join shop_products sp on sp.name = m.product_name and sp.deleted_at is null
where not exists (
    select 1 from shop_discount_policy_products x where x.policy_id = dp.id and x.product_id = sp.id
);

-- 10-A. Shop coupon issues - Step 1 of circular FK (order_id = NULL first; 5 rows: 3 used, 2 unused available)
insert into shop_coupon_issues (coupon_id, user_id, order_id, used, used_at, created_at, updated_at)
select sc.id, u.id, null, ci.used, ci.used_at, now(6), now(6)
from (
    select 'DEV-WELCOME-3000' as code, 'minji.kim@example.com' as email, 1 as used, timestamp '2026-11-05 10:15:00' as used_at
    union all select 'DEV-CARE-5000', 'junho.park@example.com', 1, timestamp '2026-11-08 14:20:00'
    union all select 'DEV-SPRING-10P', 'doyoon.choi@example.com', 1, timestamp '2026-11-22 16:40:00'
    union all select 'DEV-WELCOME-3000', 'seoyeon.lee@example.com', 0, null
    union all select 'DEV-SPRING-10P', 'haeun.jung@example.com', 0, null
) ci
join shop_coupons sc on sc.code = ci.code and sc.deleted_at is null
join users u on u.email = ci.email and u.deleted_at is null
where not exists (
    select 1 from shop_coupon_issues x where x.coupon_id = sc.id and x.user_id = u.id
);

-- 10-B. Shop orders - Step 2 of circular FK (4 rows; exact arithmetic verified against ShopOrderItemService)
--   ORD-01 (minji):   40,000 - (2,000 product + 3,000 coupon + 1,000 point) = 34,000 (DELIVERED)
--   ORD-02 (junho):   48,000 - (5,000 coupon + 2,000 point)                 = 41,000 (DELIVERED)
--   ORD-03 (seoyeon): 60,000 - (2,400 category)                             = 57,600 (SHIPPED)
--   ORD-04 (doyoon):  30,000 - (3,000 coupon)                               = 27,000 (PAID)
insert into shop_orders (
    user_id, coupon_issue_id, amount, currency, discount_amount, discount_currency, used_point,
    status, receiver_name, receiver_phone, country, state, city, street, zip_code, delivery_memo,
    created_at, updated_at
)
select u.id, ci.id, o.amount, 'KRW', o.discount_amount, 'KRW', o.used_point,
       o.status, o.receiver_name, o.receiver_phone, 'KR', o.state, o.city, o.street, o.zip_code, o.delivery_memo,
       now(6), now(6)
from (
    select 'minji.kim@example.com' as email, 'DEV-WELCOME-3000' as coupon_code,
           34000 as amount, 6000 as discount_amount, 1000 as used_point, 'DELIVERED' as status,
           '김민지' as receiver_name, '010-0000-0101' as receiver_phone,
           '서울특별시' as state, '마포구' as city, '예시로 101길 12' as street, '04001' as zip_code,
           '[DEV-ORD-01] 문 앞에 놓아주세요' as delivery_memo
    union all select 'junho.park@example.com', 'DEV-CARE-5000',
           41000, 7000, 2000, 'DELIVERED',
           '박준호', '010-0000-0103',
           '경기도', '성남시 분당구', '가상중앙로 303, 102동', '13501',
           '[DEV-ORD-02] 배송 전 연락 부탁드립니다'
    union all select 'seoyeon.lee@example.com', null,
           57600, 2400, 0, 'SHIPPED',
           '이서연', '010-0000-0104',
           '부산광역시', '해운대구', '테스트해변로 404, 305호', '48001',
           '[DEV-ORD-03] 택배함에 보관해 주세요'
    union all select 'doyoon.choi@example.com', 'DEV-SPRING-10P',
           27000, 3000, 0, 'PAID',
           '최도윤', '010-0000-0105',
           '대전광역시', '유성구', '개발연구로 505, 201호', '34101',
           '[DEV-ORD-04] 부재 시 문 앞 보관'
) o
join users u on u.email = o.email and u.deleted_at is null
left join shop_coupons sc on sc.code = o.coupon_code and sc.deleted_at is null
left join shop_coupon_issues ci on ci.coupon_id = sc.id and ci.user_id = u.id and ci.deleted_at is null
where not exists (
    select 1 from shop_orders x where x.user_id = u.id and x.delivery_memo = o.delivery_memo
);

-- 10-C. Shop coupon issues - Step 3 of circular FK (backfill order_id on used coupons)
update shop_coupon_issues ci
join shop_orders o on o.coupon_issue_id = ci.id
set ci.order_id = o.id
where ci.order_id is null;

-- 11. Shop order items (6 rows)
insert into shop_order_items (order_id, product_id, quantity, amount, currency, option_json_snapshot, created_at, updated_at)
select o.id, sp.id, oi.qty, oi.unit_amount, 'KRW', oi.opt_json, now(6), now(6)
from (
    select '[DEV-ORD-01] 문 앞에 놓아주세요' as memo, '예시 연어 동결건조 사료 1.5kg' as product_name,
           1 as qty, 28000 as unit_amount, '{"option":"기본 1.5kg"}' as opt_json
    union all select '[DEV-ORD-01] 문 앞에 놓아주세요', '예시 닭가슴살 저키 간식 300g',
           1, 12000, '{"option":"오리지널 300g"}'
    union all select '[DEV-ORD-02] 배송 전 연락 부탁드립니다', '예시 미끄럼방지 관절매트 4장',
           1, 48000, '{"option":"베이지 4장"}'
    union all select '[DEV-ORD-03] 택배함에 보관해 주세요', '예시 고양이 헤어볼 케어 사료 1.2kg',
           1, 24000, '{"option":"기본 1.2kg"}'
    union all select '[DEV-ORD-03] 택배함에 보관해 주세요', '예시 고양이 원목 스크래처 하우스',
           1, 36000, '{}'
    union all select '[DEV-ORD-04] 부재 시 문 앞 보관', '예시 치석 관리 덴탈껌 20개입',
           2, 15000, '{}'
) oi
join shop_orders o on o.delivery_memo = oi.memo and o.deleted_at is null
join shop_products sp on sp.name = oi.product_name and sp.deleted_at is null
where not exists (
    select 1 from shop_order_items x where x.order_id = o.id and x.product_id = sp.id
);

-- 12. Shop order item options (4 rows)
insert into shop_order_item_options (order_item_id, name_snapshot, amount, currency, created_at, updated_at)
select oi.id, opt.name_snapshot, opt.amount, 'KRW', now(6), now(6)
from (
    select '[DEV-ORD-01] 문 앞에 놓아주세요' as memo, '예시 연어 동결건조 사료 1.5kg' as product_name, '기본 1.5kg' as name_snapshot, 0 as amount
    union all select '[DEV-ORD-01] 문 앞에 놓아주세요', '예시 닭가슴살 저키 간식 300g', '오리지널 300g', 0
    union all select '[DEV-ORD-02] 배송 전 연락 부탁드립니다', '예시 미끄럼방지 관절매트 4장', '베이지 4장', 0
    union all select '[DEV-ORD-03] 택배함에 보관해 주세요', '예시 고양이 헤어볼 케어 사료 1.2kg', '기본 1.2kg', 0
) opt
join shop_orders o on o.delivery_memo = opt.memo and o.deleted_at is null
join shop_products sp on sp.name = opt.product_name and sp.deleted_at is null
join shop_order_items oi on oi.order_id = o.id and oi.product_id = sp.id and oi.deleted_at is null
where not exists (
    select 1 from shop_order_item_options x where x.order_item_id = oi.id and x.name_snapshot = opt.name_snapshot
);

-- 13. Shop order discount breakdown (7 rows; sums per order equal shop_orders.discount_amount)
insert into shop_order_discount (
    order_id, order_item_id, discount_type, discount_amount, priority, reference_id, created_at, updated_at
)
select o.id, oi.id, d.discount_type, d.discount_amount, d.priority,
       coalesce(dp.id, sc.id), now(6), now(6)
from (
    -- ORD-01: 2000 + 3000 + 1000 = 6000
    select '[DEV-ORD-01] 문 앞에 놓아주세요' as memo, '예시 연어 동결건조 사료 1.5kg' as product_name,
           'PRODUCT' as discount_type, 2000 as discount_amount, 1 as priority,
           '[시드] 연어 사료 2,000원 즉시할인' as policy_name, null as coupon_code
    union all select '[DEV-ORD-01] 문 앞에 놓아주세요', null, 'COUPON', 3000, 2, null, 'DEV-WELCOME-3000'
    union all select '[DEV-ORD-01] 문 앞에 놓아주세요', null, 'POINT', 1000, 3, null, null
    -- ORD-02: 5000 + 2000 = 7000
    union all select '[DEV-ORD-02] 배송 전 연락 부탁드립니다', null, 'COUPON', 5000, 2, null, 'DEV-CARE-5000'
    union all select '[DEV-ORD-02] 배송 전 연락 부탁드립니다', null, 'POINT', 2000, 3, null, null
    -- ORD-03: 2400
    union all select '[DEV-ORD-03] 택배함에 보관해 주세요', '예시 고양이 헤어볼 케어 사료 1.2kg',
           'CATEGORY', 2400, 1, '[시드] 고양이 사료 카테고리 10% 할인', null
    -- ORD-04: 3000
    union all select '[DEV-ORD-04] 부재 시 문 앞 보관', null, 'COUPON', 3000, 2, null, 'DEV-SPRING-10P'
) d
join shop_orders o on o.delivery_memo = d.memo and o.deleted_at is null
left join shop_products sp on sp.name = d.product_name and sp.deleted_at is null
left join shop_order_items oi on oi.order_id = o.id and oi.product_id = sp.id and oi.deleted_at is null
left join shop_discount_policies dp on dp.name = d.policy_name and dp.deleted_at is null
left join shop_coupons sc on sc.code = d.coupon_code and sc.deleted_at is null
where not exists (
    select 1 from shop_order_discount x
    where x.order_id = o.id and x.discount_type = d.discount_type and (x.order_item_id <=> oi.id)
);

-- 14. Shop payment logs (4 rows; synthetic local transaction IDs & JSON summary compatible with PaymentApprovalLedger & PaymentReceipt)
insert into shop_payment_logs (order_id, method, status, pg_transaction_id, raw_payload, created_at, updated_at)
select o.id, p.method, 'PAID', p.pg_tx_id,
       concat('{"orderId":"mypetlog1234567890_', o.id, '","paymentKey":"', p.pg_tx_id, '","currency":"KRW","status":"DONE","totalAmount":', cast(o.amount as unsigned), '}'),
       now(6), now(6)
from (
    select '[DEV-ORD-01] 문 앞에 놓아주세요' as memo, 'TOSS' as method, 'seed_tx_ord_01' as pg_tx_id
    union all select '[DEV-ORD-02] 배송 전 연락 부탁드립니다', 'TOSS', 'seed_tx_ord_02'
    union all select '[DEV-ORD-03] 택배함에 보관해 주세요', 'TOSS', 'seed_tx_ord_03'
    union all select '[DEV-ORD-04] 부재 시 문 앞 보관', 'TOSS', 'seed_tx_ord_04'
) p
join shop_orders o on o.delivery_memo = p.memo and o.deleted_at is null
where not exists (
    select 1 from shop_payment_logs x where x.order_id = o.id and x.pg_transaction_id = p.pg_tx_id
);

-- 15. Shop points (5 rows; 1 per user; balance = SUM(EARN) - SUM(USE) - SUM(EXPIRE))
insert into shop_points (user_id, balance, created_at, updated_at)
select u.id, p.balance, now(6), now(6)
from (
    select 'minji.kim@example.com' as email, 5700 as balance
    union all select 'junho.park@example.com', 5050
    union all select 'seoyeon.lee@example.com', 5880
    union all select 'doyoon.choi@example.com', 3350
    union all select 'haeun.jung@example.com', 2500
) p
join users u on u.email = p.email and u.deleted_at is null
where not exists (select 1 from shop_points x where x.user_id = u.id);

-- 16. Shop point history (12 rows; aligns with shop_orders.used_point, 5% payment rewards, and shop_points.balance)
insert into shop_point_history (user_id, order_id, type, amount, description, created_at, updated_at)
select u.id, o.id, h.type, h.amount, h.description, now(6), now(6)
from (
    -- minji: +5000 -1000 +1700 = 5700
    select 'minji.kim@example.com' as email, null as memo, 'EARN' as type, 5000 as amount, '[시드] 회원가입 환영 포인트' as description
    union all select 'minji.kim@example.com', '[DEV-ORD-01] 문 앞에 놓아주세요', 'USE', 1000, '주문 사용'
    union all select 'minji.kim@example.com', '[DEV-ORD-01] 문 앞에 놓아주세요', 'EARN', 1700, '결제 포인트 적립'
    -- junho: +5000 -2000 +2050 = 5050
    union all select 'junho.park@example.com', null, 'EARN', 5000, '[시드] 회원가입 환영 포인트'
    union all select 'junho.park@example.com', '[DEV-ORD-02] 배송 전 연락 부탁드립니다', 'USE', 2000, '주문 사용'
    union all select 'junho.park@example.com', '[DEV-ORD-02] 배송 전 연락 부탁드립니다', 'EARN', 2050, '결제 포인트 적립'
    -- seoyeon: +3000 +2880 = 5880
    union all select 'seoyeon.lee@example.com', null, 'EARN', 3000, '[시드] 회원가입 환영 포인트'
    union all select 'seoyeon.lee@example.com', '[DEV-ORD-03] 택배함에 보관해 주세요', 'EARN', 2880, '결제 포인트 적립'
    -- doyoon: +2000 +1350 = 3350
    union all select 'doyoon.choi@example.com', null, 'EARN', 2000, '[시드] 회원가입 환영 포인트'
    union all select 'doyoon.choi@example.com', '[DEV-ORD-04] 부재 시 문 앞 보관', 'EARN', 1350, '결제 포인트 적립'
    -- haeun: +3000 -500 = 2500
    union all select 'haeun.jung@example.com', null, 'EARN', 3000, '[시드] 회원가입 환영 포인트'
    union all select 'haeun.jung@example.com', null, 'EXPIRE', 500, '[시드] 이벤트 포인트 유효기간 만료'
) h
join users u on u.email = h.email and u.deleted_at is null
left join shop_orders o on o.delivery_memo = h.memo and o.deleted_at is null
where not exists (
    select 1 from shop_point_history x
    where x.user_id = u.id and x.type = h.type and x.description = h.description and (x.order_id <=> o.id)
);

-- 17. Shop reviews (3 rows; 1 per DELIVERED order_item; reuses shop product images)
insert into shop_reviews (order_item_id, rating, content, image_url, created_at, updated_at)
select oi.id, r.rating, r.content, r.image_url, now(6), now(6)
from (
    select '[DEV-ORD-01] 문 앞에 놓아주세요' as memo, '예시 연어 동결건조 사료 1.5kg' as product_name,
           5 as rating, '기호성이 좋고 알갱이 크기가 소형견에게 적당합니다.' as content,
           '${seed_public_base}/seed/shop/shop-salmon-feed.jpg' as image_url
    union all select '[DEV-ORD-01] 문 앞에 놓아주세요', '예시 닭가슴살 저키 간식 300g',
           4, '냄새가 자극적이지 않고 잘게 찢어 급여하기 편합니다.',
           '${seed_public_base}/seed/shop/shop-chicken-jerky.jpg'
    union all select '[DEV-ORD-02] 배송 전 연락 부탁드립니다', '예시 미끄럼방지 관절매트 4장',
           5, '거실에 깔아 두니 닥스훈트가 미끄러지지 않고 안정적으로 걷습니다.',
           '${seed_public_base}/seed/shop/shop-joint-mat.jpg'
) r
join shop_orders o on o.delivery_memo = r.memo and o.deleted_at is null
join shop_products sp on sp.name = r.product_name and sp.deleted_at is null
join shop_order_items oi on oi.order_id = o.id and oi.product_id = sp.id and oi.deleted_at is null
where not exists (select 1 from shop_reviews x where x.order_item_id = oi.id);

update shop_reviews sr
join shop_order_items oi on oi.id = sr.order_item_id
join shop_products sp on sp.id = oi.product_id
join (
    select '예시 연어 동결건조 사료 1.5kg' as name, '${seed_public_base}/seed/shop/shop-salmon-feed.jpg' as url
    union all select '예시 닭가슴살 저키 간식 300g', '${seed_public_base}/seed/shop/shop-chicken-jerky.jpg'
    union all select '예시 미끄럼방지 관절매트 4장', '${seed_public_base}/seed/shop/shop-joint-mat.jpg'
) img on img.name = sp.name
set sr.image_url = img.url
where sr.image_url is null;

-- 18. Shop stock history (5 rows)
insert into shop_stock_history (product_id, changed_by, change_qty, reason, created_at, updated_at)
select sp.id, u.id, sh.change_qty, sh.reason, now(6), now(6)
from (
    select '예시 연어 동결건조 사료 1.5kg' as product_name, 'admin@example.com' as email, 50 as change_qty, 'INITIAL_INBOUND' as reason
    union all select '예시 연어 동결건조 사료 1.5kg', 'minji.kim@example.com', -1, 'ORDER_PAID_DEV_01'
    union all select '예시 미끄럼방지 관절매트 4장', 'admin@example.com', 30, 'INITIAL_INBOUND'
    union all select '예시 미끄럼방지 관절매트 4장', 'junho.park@example.com', -1, 'ORDER_PAID_DEV_02'
    union all select '예시 치석 관리 덴탈껌 20개입', 'doyoon.choi@example.com', -2, 'ORDER_PAID_DEV_04'
) sh
join shop_products sp on sp.name = sh.product_name and sp.deleted_at is null
join users u on u.email = sh.email and u.deleted_at is null
where not exists (
    select 1 from shop_stock_history x
    where x.product_id = sp.id and x.changed_by = u.id and x.reason = sh.reason
);
