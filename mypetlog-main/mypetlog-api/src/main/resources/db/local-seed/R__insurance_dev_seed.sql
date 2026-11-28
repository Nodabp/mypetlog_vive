-- Local development seed for insurance domain dummy data (loaded ONLY in the "local" profile via classpath:db/local-seed).
-- Executes after R__01_dev_users_pets_seed.sql (alphabetical Flyway repeatable order).
-- Production reference data lives in migrations: breeds, SPINE coverage item and verified breed_risk_tags in V4,
-- roles and the full pet_types list in V5.
-- All insurer names, product names, URLs, reviews, and matches here are fictional and comply with
-- docs/INSURANCE_COPY_GUIDE_2026-11-28.md (no banned solicitation/superlative/guarantee expressions).
-- Idempotent: every statement skips rows that already exist by natural key.

-- Remove the old illustrative tags that earlier versions of this seed inserted; they were unsourced and may contradict V4.
delete from breed_risk_tags where source_note = '개발용 예시 데이터 - 수의학 자료 검수 전';

-- 1. Fictional insurance products (7 rows: 5 active PUBLISHED, 1 DRAFT, 1 inactive ARCHIVED)
insert into insurance_products (name, coverage_detail, exclusions, provider_name, plan_code, active, created_at, updated_at)
select p.name, p.coverage_detail, p.exclusions, p.provider_name, p.plan_code, p.active, now(6), now(6)
from (
    select '예시 반려견 튼튼케어' as name,
           '공시 요약(예시): 상해·입원·통원·수술과 슬개골·관절·척추 항목이 포함된 반려견 참고 플랜' as coverage_detail,
           '예시 데이터입니다. 기왕증 및 세부 면책 사항은 각 보험사의 공식 약관에서 확인해 주세요.' as exclusions,
           '가상펫보험(예시)' as provider_name,
           'DEMO-DOG-1' as plan_code,
           1 as active
    union all select '반려안심 펫플랜 A (예시)',
           '공시 요약(예시): 상해·입원·수술과 슬개골·관절·심장·치과·피부·안과·호흡기·척추 항목이 포함된 반려견 참고 플랜',
           '예시 데이터입니다. 보장 한도와 면책·대기 조건은 공식 상품요약서와 약관에서 확인해 주세요.',
           '가상손해보험',
           'DEMO-DOG-2',
           1
    union all select '예시 반려묘 포근케어',
           '공시 요약(예시): 상해·입원·수술과 비뇨기·신장·치과·안과·호흡기 항목이 포함된 반려묘 참고 플랜',
           '예시 데이터입니다. 세부 면책 사항과 가입 가능 연령은 공식 약관에서 확인해 주세요.',
           '가상펫보험(예시)',
           'DEMO-CAT-1',
           1
    union all select '시니어 반려묘 케어플랜 (예시)',
           '공시 요약(예시): 중·노령 반려묘를 고려해 비뇨기·신장·심장·치과·안과·관절 항목을 포함한 참고 플랜',
           '예시 데이터입니다. 갱신 조건과 면책·감액 기준은 공식 약관에서 확인해 주세요.',
           '가상손해보험',
           'DEMO-CAT-2',
           1
    union all select '예시 올케어 플랜',
           '공시 요약(예시): 강아지·고양이 공통 상해·입원·통원·수술·피부·심장 항목 참고 플랜',
           '예시 데이터입니다. 확인일이 180일을 경과한 예시 상품으로 최신 약관 확인이 필요합니다.',
           '가상펫보험(예시)',
           'DEMO-ALL-1',
           1
    union all select '검수대기 반려견 플랜 (예시)',
           '공시 요약(예시): 어드민 검수 대기(DRAFT) 상태 확인용 참고 플랜',
           '예시 데이터입니다. 검수 완료 전에는 고객 화면에 노출되지 않습니다.',
           '예시손해보험',
           'DEMO-DOG-DRAFT',
           1
    union all select '종료 반려묘 플랜 (예시)',
           '공시 요약(예시): 보관(ARCHIVED)·비활성 상태 확인용 참고 플랜',
           '예시 데이터입니다. 판매 종료 상태로 고객 화면에 노출되지 않습니다.',
           '예시손해보험',
           'DEMO-CAT-ARCHIVED',
           0
) p
where not exists (select 1 from insurance_products x where x.plan_code = p.plan_code);

-- 2. Structured product terms (7 rows; 1:1 with insurance_products)
insert into insurance_product_terms (
    product_id, target_species, min_join_age_months, max_join_age_months, renewal_limit_age_years,
    monthly_premium_from_amount, monthly_premium_from_currency, premium_basis,
    coverage_rate_percent, deductible_amount, deductible_currency, waiting_period_days,
    source_url, source_checked_at, review_status, created_at, updated_at
)
select ip.id, t.target_species, t.min_age, t.max_age, t.renewal,
       t.premium, 'KRW', t.basis,
       t.rate, t.deductible, 'KRW', t.waiting,
       t.url, t.checked, t.review_status, now(6), now(6)
from (
    select 'DEMO-DOG-1' as plan_code, 'DOG' as target_species, 2 as min_age, 96 as max_age, 15 as renewal,
           32000 as premium, '예시: 만 3세 소형견·보장비율 70% 기준' as basis, 70 as rate, 20000 as deductible, 30 as waiting,
           'https://example.invalid/insurance/demo-dog-1' as url, date '2026-11-01' as checked, 'PUBLISHED' as review_status
    union all select 'DEMO-DOG-2', 'DOG', 2, 144, 18,
           44000, '예시: 만 5세 반려견·보장비율 80% 기준', 80, 30000, 30,
           'https://example.invalid/insurance/demo-dog-2', date '2026-11-15', 'PUBLISHED'
    union all select 'DEMO-CAT-1', 'CAT', 2, 120, 15,
           28000, '예시: 만 3세 반려묘·보장비율 80% 기준', 80, 10000, 14,
           'https://example.invalid/insurance/demo-cat-1', date '2026-11-01', 'PUBLISHED'
    union all select 'DEMO-CAT-2', 'CAT', 2, 168, 20,
           39000, '예시: 만 10세 반려묘·보장비율 70% 기준', 70, 20000, 30,
           'https://example.invalid/insurance/demo-cat-2', date '2026-11-20', 'PUBLISHED'
    union all select 'DEMO-ALL-1', 'BOTH', 0, 84, 12,
           21000, '예시: 만 3세 공통·보장비율 50% 기준', 50, 50000, 60,
           'https://example.invalid/insurance/demo-all-1', date '2026-03-01', 'PUBLISHED'
    union all select 'DEMO-DOG-DRAFT', 'DOG', 2, 96, 15,
           35000, '예시: 검수 전 초안 기준', 70, 20000, 30,
           'https://example.invalid/insurance/demo-dog-draft', date '2026-11-25', 'DRAFT'
    union all select 'DEMO-CAT-ARCHIVED', 'CAT', 2, 120, 15,
           26000, '예시: 판매 종료 참고 기준', 60, 30000, 30,
           'https://example.invalid/insurance/demo-cat-archived', date '2025-12-01', 'ARCHIVED'
) t
join insurance_products ip on ip.plan_code = t.plan_code
where not exists (select 1 from insurance_product_terms x where x.product_id = ip.id);

-- 3. Product coverage mappings (includes SPINE on dog plans)
insert into insurance_product_coverages (product_id, coverage_item_id, limit_amount, limit_currency, note, created_at, updated_at)
select ip.id, ci.id, c.limit_amount, case when c.limit_amount is not null then 'KRW' else null end, c.note, now(6), now(6)
from (
    -- DEMO-DOG-1 (7 items)
    select 'DEMO-DOG-1' as plan_code, 'ACCIDENT' as code, 5000000 as limit_amount, '예시: 연간 한도 기준' as note
    union all select 'DEMO-DOG-1', 'SURGERY', 2000000, '예시: 회당 한도 기준'
    union all select 'DEMO-DOG-1', 'HOSPITALIZATION', 150000, '예시: 1일 한도 기준'
    union all select 'DEMO-DOG-1', 'OUTPATIENT', 150000, '예시: 1일 한도 기준'
    union all select 'DEMO-DOG-1', 'PATELLA', 1500000, '예시: 슬개골 대기기간 약관 확인'
    union all select 'DEMO-DOG-1', 'JOINT', 1500000, '예시: 관절 질환 약관 확인'
    union all select 'DEMO-DOG-1', 'SPINE', 1500000, '예시: 척추·디스크 수술 특약 참고'

    -- DEMO-DOG-2 (11 items)
    union all select 'DEMO-DOG-2', 'ACCIDENT', 10000000, '예시: 연간 한도 기준'
    union all select 'DEMO-DOG-2', 'SURGERY', 2500000, '예시: 회당 한도 기준'
    union all select 'DEMO-DOG-2', 'HOSPITALIZATION', 200000, '예시: 1일 한도 기준'
    union all select 'DEMO-DOG-2', 'PATELLA', 2000000, '예시: 슬개골 보장 참고'
    union all select 'DEMO-DOG-2', 'JOINT', 2000000, '예시: 관절 보장 참고'
    union all select 'DEMO-DOG-2', 'HEART', 1500000, '예시: 심장 질환 약관 확인'
    union all select 'DEMO-DOG-2', 'DENTAL', 500000, '예시: 치주 질환 특약 참고'
    union all select 'DEMO-DOG-2', 'SKIN', 1000000, '예시: 피부 질환 약관 확인'
    union all select 'DEMO-DOG-2', 'EYE', 1000000, '예시: 안과 질환 약관 확인'
    union all select 'DEMO-DOG-2', 'RESPIRATORY', 1500000, '예시: 호흡기 질환 약관 확인'
    union all select 'DEMO-DOG-2', 'SPINE', 2000000, '예시: 척추·디스크 질환 약관 확인'

    -- DEMO-CAT-1 (7 items)
    union all select 'DEMO-CAT-1', 'ACCIDENT', 5000000, '예시: 연간 한도 기준'
    union all select 'DEMO-CAT-1', 'SURGERY', 2000000, '예시: 회당 한도 기준'
    union all select 'DEMO-CAT-1', 'HOSPITALIZATION', 150000, '예시: 1일 한도 기준'
    union all select 'DEMO-CAT-1', 'URINARY', 1500000, '예시: 비뇨기·신장 질환 약관 확인'
    union all select 'DEMO-CAT-1', 'DENTAL', 500000, '예시: 치과 치료 특약 참고'
    union all select 'DEMO-CAT-1', 'EYE', 1000000, '예시: 안과 질환 약관 확인'
    union all select 'DEMO-CAT-1', 'RESPIRATORY', 1000000, '예시: 호흡기 질환 약관 확인'

    -- DEMO-CAT-2 (8 items)
    union all select 'DEMO-CAT-2', 'ACCIDENT', 7000000, '예시: 연간 한도 기준'
    union all select 'DEMO-CAT-2', 'SURGERY', 2000000, '예시: 회당 한도 기준'
    union all select 'DEMO-CAT-2', 'HOSPITALIZATION', 150000, '예시: 1일 한도 기준'
    union all select 'DEMO-CAT-2', 'URINARY', 2000000, '예시: 비뇨기·신장 질환 약관 확인'
    union all select 'DEMO-CAT-2', 'DENTAL', 600000, '예시: 치주 질환 약관 확인'
    union all select 'DEMO-CAT-2', 'HEART', 1500000, '예시: 심장 질환 약관 확인'
    union all select 'DEMO-CAT-2', 'EYE', 1000000, '예시: 안과 질환 약관 확인'
    union all select 'DEMO-CAT-2', 'JOINT', 1000000, '예시: 관절 질환 약관 확인'

    -- DEMO-ALL-1 (6 items)
    union all select 'DEMO-ALL-1', 'ACCIDENT', 3000000, '예시: 연간 한도 기준'
    union all select 'DEMO-ALL-1', 'SURGERY', 1000000, '예시: 회당 한도 기준'
    union all select 'DEMO-ALL-1', 'HOSPITALIZATION', 100000, '예시: 1일 한도 기준'
    union all select 'DEMO-ALL-1', 'OUTPATIENT', 100000, '예시: 1일 한도 기준'
    union all select 'DEMO-ALL-1', 'SKIN', 500000, '예시: 피부 질환 약관 확인'
    union all select 'DEMO-ALL-1', 'HEART', 1000000, '예시: 심장 질환 약관 확인'

    -- DEMO-DOG-DRAFT (3 items)
    union all select 'DEMO-DOG-DRAFT', 'ACCIDENT', 5000000, '예시: 초안 검토 중'
    union all select 'DEMO-DOG-DRAFT', 'SURGERY', 1500000, '예시: 초안 검토 중'
    union all select 'DEMO-DOG-DRAFT', 'PATELLA', 1000000, '예시: 초안 검토 중'

    -- DEMO-CAT-ARCHIVED (2 items)
    union all select 'DEMO-CAT-ARCHIVED', 'ACCIDENT', 3000000, '예시: 종료 상품 기록'
    union all select 'DEMO-CAT-ARCHIVED', 'URINARY', 1000000, '예시: 종료 상품 기록'
) c
join insurance_products ip on ip.plan_code = c.plan_code
join coverage_items ci on ci.code = c.code and ci.deleted_at is null
where not exists (
    select 1 from insurance_product_coverages x
    where x.product_id = ip.id and x.coverage_item_id = ci.id
);

-- 4. Insurance reviews (15 fictional neutral reviews; overlapping breeds, mixed claim statuses, 1 HIDDEN for admin toggle)
insert into insurance_reviews (
    author_id, product_id, pet_id, breed_id, age_band, rating, claim_status, claim_coverage_item_id, visibility, content, created_at, updated_at
)
select u.id, ip.id, p.id, pb.id, r.age_band, r.rating, r.claim_status, ci.id, r.visibility, r.content, now(6), now(6)
from (
    -- DEMO-DOG-1 (4 rows: 말티즈 x2, 닥스훈트 x1, 프렌치 불독 x1)
    select 'minji.kim@example.com' as email, 'DEMO-DOG-1' as plan_code, 'DEV-CHIP-0001' as chip,
           'DOG' as type_code, '말티즈' as breed_name, 'PUPPY' as age_band, 4 as rating,
           'PAID' as claim_status, 'PATELLA' as cov_code, 'VISIBLE' as visibility,
           '공시 요약서에서 슬개골 및 기본 수술 항목과 대기기간 조건을 함께 확인한 뒤 진료비를 청구해 지급 완료 안내를 받았습니다.' as content
    union all select 'haeun.jung@example.com', 'DEMO-DOG-1', null,
           'DOG', '말티즈', 'ADULT', 5,
           'PARTIAL', 'SURGERY', 'VISIBLE',
           '수술비 청구 시 약관에 명시된 자기부담금과 공제 항목을 제외하고 일부 지급으로 정산되어 기준이 명확했습니다.'
    union all select 'junho.park@example.com', 'DEMO-DOG-1', 'DEV-CHIP-0004',
           'DOG', '닥스훈트', 'ADULT', 4,
           'NONE', null, 'VISIBLE',
           '아직 보험금 청구 이력은 없으나 척추 및 관절 보장 범위와 대기기간 조건을 비교할 때 참고가 되었습니다.'
    union all select 'doyoon.choi@example.com', 'DEMO-DOG-1', 'DEV-CHIP-0008',
           'DOG', '프렌치 불독', 'ADULT', 3,
           'DENIED', 'OUTPATIENT', 'VISIBLE',
           '통원 진료 청구를 진행했으나 기왕증 확인 및 약관상 면책 기간에 해당해 미지급 안내를 받았습니다.'

    -- DEMO-DOG-2 (5 rows: 닥스훈트 x2, 말티즈 x1, 프렌치 불독 x1, 골든 리트리버 x1)
    union all select 'junho.park@example.com', 'DEMO-DOG-2', 'DEV-CHIP-0004',
           'DOG', '닥스훈트', 'ADULT', 5,
           'PAID', 'SPINE', 'VISIBLE',
           '척추·디스크 항목과 자기부담금 기준이 표로 정리되어 있어 서류 준비 후 지급 완료 처리를 받았습니다.'
    union all select 'haeun.jung@example.com', 'DEMO-DOG-2', null,
           'DOG', '닥스훈트', 'SENIOR', 4,
           'PARTIAL', 'DENTAL', 'VISIBLE',
           '치과 치료 청구에서 약관상 특약 한도 범위 내 금액만 일부 지급되었고 세부 명세 안내가 제공되었습니다.'
    union all select 'doyoon.choi@example.com', 'DEMO-DOG-2', 'DEV-CHIP-0008',
           'DOG', '프렌치 불독', 'ADULT', 4,
           'PAID', 'SKIN', 'VISIBLE',
           '단두종 호흡기와 피부 항목 포함 여부 및 면책 기간을 공식 페이지와 대조한 뒤 피부 진료비를 정상 지급받았습니다.'
    union all select 'minji.kim@example.com', 'DEMO-DOG-2', 'DEV-CHIP-0001',
           'DOG', '말티즈', 'PUPPY', 5,
           'PAID', 'PATELLA', 'VISIBLE',
           '슬개골 관련 대기기간이 지난 뒤 정형외과 진료 영수증과 진단서를 제출해 지급 완료 결과를 확인했습니다.'
    union all select 'seoyeon.lee@example.com', 'DEMO-DOG-2', 'DEV-CHIP-0006',
           'DOG', '골든 리트리버', 'SENIOR', 3,
           'DENIED', 'JOINT', 'VISIBLE',
           '노령견 관절 검진 항목으로 청구했으나 예방 목적 검진은 약관상 보상 제외 대상이라 미지급으로 안내되었습니다.'

    -- DEMO-CAT-1 (2 rows: 코리안 숏헤어 x2)
    union all select 'minji.kim@example.com', 'DEMO-CAT-1', 'DEV-CHIP-0002',
           'CAT', '코리안 숏헤어', 'SENIOR', 4,
           'PAID', 'URINARY', 'VISIBLE',
           '비뇨기 진료 후 진단서와 세부 내역서를 첨부해 청구했고 약관 기준에 따라 지급 완료되었습니다.'
    union all select 'haeun.jung@example.com', 'DEMO-CAT-1', null,
           'CAT', '코리안 숏헤어', 'ADULT', 4,
           'PARTIAL', 'DENTAL', 'VISIBLE',
           '치과 치료 중 스케일링 비용은 제외되고 발치 관련 치료비만 일부 지급되어 약관 확인이 중요했습니다.'

    -- DEMO-CAT-2 (2 rows: 브리티시 숏헤어 x1, 코리안 숏헤어 x1)
    union all select 'seoyeon.lee@example.com', 'DEMO-CAT-2', 'DEV-CHIP-0007',
           'CAT', '브리티시 숏헤어', 'ADULT', 4,
           'PAID', 'URINARY', 'VISIBLE',
           '중·노령 반려묘 가입 가능 연령과 비뇨기·심장 보장 항목을 확인한 뒤 비뇨기 진료비 지급을 받았습니다.'
    union all select 'minji.kim@example.com', 'DEMO-CAT-2', 'DEV-CHIP-0002',
           'CAT', '코리안 숏헤어', 'SENIOR', 5,
           'PARTIAL', 'HEART', 'VISIBLE',
           '심장 초음파 검사 및 투약 비용 중 약관 한도 기준에 해당하는 부분만 일부 지급 처리되었습니다.'

    -- DEMO-ALL-1 (2 rows: 품종 미지정 VISIBLE x1, 프렌치 불독 HIDDEN x1)
    union all select 'minji.kim@example.com', 'DEMO-ALL-1', 'DEV-CHIP-0003',
           null, null, 'ADULT', 3,
           'NONE', null, 'VISIBLE',
           '공시 확인일이 오래되어 정보 갱신 필요 표시가 안내되어 최신 약관을 별도로 확인했습니다.'
    union all select 'doyoon.choi@example.com', 'DEMO-ALL-1', 'DEV-CHIP-0008',
           'DOG', '프렌치 불독', 'ADULT', 2,
           'DENIED', 'SKIN', 'HIDDEN',
           '어드민 숨김 상태 노출 제어 확인용 가상 후기입니다.'
) r
join users u on u.email = r.email and u.deleted_at is null
join insurance_products ip on ip.plan_code = r.plan_code and ip.deleted_at is null
left join pets p on p.microchip_number = r.chip and p.owner_id = u.id and p.deleted_at is null
left join (select code, min(id) as id from pet_types where deleted_at is null group by code) pt
  on pt.code = r.type_code
left join (select type_id, name, min(id) as id from pet_breeds where deleted_at is null group by type_id, name) pb
  on pb.type_id = pt.id and pb.name = r.breed_name
left join coverage_items ci on ci.code = r.cov_code and ci.deleted_at is null
where (r.breed_name is null or pb.id is not null)
  and not exists (
      select 1 from insurance_reviews x
      where x.author_id = u.id and x.product_id = ip.id
  );

-- Backfill snapshot/claim columns on pre-V7 local seed rows when re-running against an existing local DB.
update insurance_reviews ir
join users u on u.id = ir.author_id and u.deleted_at is null
join insurance_products ip on ip.id = ir.product_id and ip.deleted_at is null
join (
    select 'minji.kim@example.com' as email, 'DEMO-DOG-1' as plan_code, 'DEV-CHIP-0001' as chip,
           'DOG' as type_code, '말티즈' as breed_name, 'PUPPY' as age_band, 'PAID' as claim_status, 'PATELLA' as cov_code
    union all select 'junho.park@example.com', 'DEMO-DOG-2', 'DEV-CHIP-0004',
           'DOG', '닥스훈트', 'ADULT', 'PAID', 'SPINE'
    union all select 'seoyeon.lee@example.com', 'DEMO-CAT-2', 'DEV-CHIP-0007',
           'CAT', '브리티시 숏헤어', 'ADULT', 'PAID', 'URINARY'
    union all select 'doyoon.choi@example.com', 'DEMO-DOG-2', 'DEV-CHIP-0008',
           'DOG', '프렌치 불독', 'ADULT', 'PAID', 'SKIN'
    union all select 'minji.kim@example.com', 'DEMO-ALL-1', 'DEV-CHIP-0003',
           null, null, 'ADULT', 'NONE', null
) bf on bf.email = u.email and bf.plan_code = ip.plan_code
left join pets p on p.microchip_number = bf.chip and p.owner_id = u.id and p.deleted_at is null
left join (select code, min(id) as id from pet_types where deleted_at is null group by code) pt
  on pt.code = bf.type_code
left join (select type_id, name, min(id) as id from pet_breeds where deleted_at is null group by type_id, name) pb
  on pb.type_id = pt.id and pb.name = bf.breed_name
left join coverage_items ci on ci.code = bf.cov_code and ci.deleted_at is null
set ir.pet_id = coalesce(ir.pet_id, p.id),
    ir.breed_id = coalesce(ir.breed_id, pb.id),
    ir.age_band = case when ir.age_band = 'UNKNOWN' then bf.age_band else ir.age_band end,
    ir.claim_status = case when ir.claim_status = 'NONE' then bf.claim_status else ir.claim_status end,
    ir.claim_coverage_item_id = coalesce(ir.claim_coverage_item_id, ci.id)
where ir.pet_id is null and ir.breed_id is null;

-- 5. Historical pet_insurance_matches (4 rows on past date 2026-11-01 so live calls today stay clean; privacy-safe snapshot)
insert into pet_insurance_matches (
    pet_id, product_id, matched_date, reason, score, rule_version, model_version,
    input_snapshot, explanation, explanation_source, status, created_at, updated_at
)
select p.id, ip.id, m.matched_date, m.reason, m.score, m.rule_version, null,
       m.input_snapshot, m.explanation, 'FALLBACK', m.status, now(6), now(6)
from (
    select 'DEV-CHIP-0001' as chip, 'DEMO-DOG-1' as plan_code, date '2026-11-01' as matched_date,
           '규칙 v1 기준 슬개골·상해·입원·수술 항목 일치(로컬 시드 기록)' as reason,
           74 as score, 'v1' as rule_version,
           '{"ruleVersion":"v1","species":"DOG","ageBand":"PUPPY","riskTags":["DENTAL","HEART","PATELLA"],"needs":["ACCIDENT:HIGH","HEART:HIGH","PATELLA:HIGH","DENTAL:MEDIUM","HOSPITALIZATION:MEDIUM","SURGERY:MEDIUM"]}' as input_snapshot,
           '반려동물의 종·품종·나이를 기준으로 우선 살펴볼 보장 항목은 상해·사고 치료, 심장 질환, 슬개골 탈구입니다. 아래 상품은 공시 자료 기준으로 필요한 보장 항목을 더 많이 포함하는 순서로 정렬했습니다. 가입 전 보험사 공식 약관과 상품설명서를 반드시 확인하세요.' as explanation,
           'SHOWN' as status
    union all select 'DEV-CHIP-0004', 'DEMO-DOG-2', date '2026-11-01',
           '규칙 v1 기준 척추·디스크·치과·기본 보장 항목 일치(로컬 시드 기록)',
           90, 'v1',
           '{"ruleVersion":"v1","species":"DOG","ageBand":"ADULT","riskTags":["DENTAL","SPINE"],"needs":["SPINE:HIGH","ACCIDENT:MEDIUM","DENTAL:MEDIUM","HOSPITALIZATION:MEDIUM","SURGERY:MEDIUM"]}',
           '반려동물의 종·품종·나이를 기준으로 우선 살펴볼 보장 항목은 척추·디스크 질환입니다. 아래 상품은 공시 자료 기준으로 필요한 보장 항목을 더 많이 포함하는 순서로 정렬했습니다. 가입 전 보험사 공식 약관과 상품설명서를 반드시 확인하세요.',
           'CLICKED'
    union all select 'DEV-CHIP-0002', 'DEMO-CAT-2', date '2026-11-01',
           '규칙 v1 기준 노령 반려묘 비뇨기·치과·심장·안과 항목 일치(로컬 시드 기록)',
           89, 'v1',
           '{"ruleVersion":"v1","species":"CAT","ageBand":"SENIOR","riskTags":["DENTAL","KIDNEY","URINARY"],"needs":["ACCIDENT:MEDIUM","DENTAL:MEDIUM","EYE:MEDIUM","HEART:MEDIUM","HOSPITALIZATION:MEDIUM","JOINT:MEDIUM","SURGERY:MEDIUM","URINARY:MEDIUM"]}',
           '반려동물의 종·품종·나이를 기준으로 우선 살펴볼 보장 항목은 상해·사고 치료, 치과 치료, 안과 질환입니다. 아래 상품은 공시 자료 기준으로 필요한 보장 항목을 더 많이 포함하는 순서로 정렬했습니다. 가입 전 보험사 공식 약관과 상품설명서를 반드시 확인하세요.',
           'SHOWN'
    union all select 'DEV-CHIP-0003', 'DEMO-ALL-1', date '2026-11-01',
           '규칙 v1 기준 품종 미지정 공통 보장 항목 일치(로컬 시드 기록)',
           78, 'v1',
           '{"ruleVersion":"v1","species":null,"ageBand":"ADULT","riskTags":[],"needs":["ACCIDENT:MEDIUM","HOSPITALIZATION:MEDIUM","SURGERY:MEDIUM"]}',
           '반려동물의 종·품종·나이를 기준으로 우선 살펴볼 보장 항목은 상해·사고 치료, 입원비, 수술비입니다. 아래 상품은 공시 자료 기준으로 필요한 보장 항목을 더 많이 포함하는 순서로 정렬했습니다. 가입 전 보험사 공식 약관과 상품설명서를 반드시 확인하세요. 일부 상품은 정보 확인일이 오래되어 갱신이 필요합니다.',
           'SHOWN'
) m
join pets p on p.microchip_number = m.chip and p.deleted_at is null
join insurance_products ip on ip.plan_code = m.plan_code and ip.deleted_at is null
where not exists (
    select 1 from pet_insurance_matches x
    where x.pet_id = p.id
      and x.product_id = ip.id
      and x.rule_version = m.rule_version
      and x.matched_date = m.matched_date
);

-- 6. Recommended supports (5 fictional rows)
insert into recommended_supports (pet_id, tag, reason, target_service_hint, model_version, created_at, updated_at)
select p.id, rs.tag, rs.reason, rs.target_service_hint, rs.model_version, now(6), now(6)
from (
    select 'DEV-CHIP-0001' as chip, '슬개골 관리' as tag,
           '어린 소형견의 관절·슬개골 기초 검진 및 발바닥 미용 관리 참고' as reason,
           '정기 건강검진·발바닥 미용' as target_service_hint, 'rule-v1' as model_version
    union all select 'DEV-CHIP-0002', '노령묘 정기검진',
           '노령 고양이의 신장·비뇨기·치과 정기 검진 주기 점검 참고',
           '시니어 종합검진·혈액검사', 'rule-v1'
    union all select 'DEV-CHIP-0004', '척추·디스크 주의',
           '장체·단족 견종의 체중 관리와 계단·미끄럼 환경 점검 참고',
           '정형외과 상담·체중 관리', 'rule-v1'
    union all select 'DEV-CHIP-0006', '노령견 관절 케어',
           '노령 대형견의 고관절·심장 정기 검진 및 재활 운동 참고',
           '대형견 시니어 검진·관절 재활', 'rule-v1'
    union all select 'DEV-CHIP-0008', '단두종 호흡·피부',
           '단두종 반려견의 피부 주름 세정 및 더위철 호흡 관리 참고',
           '피부 케어·안과 기초 검진', 'rule-v1'
) rs
join pets p on p.microchip_number = rs.chip and p.deleted_at is null
where not exists (
    select 1 from recommended_supports x
    where x.pet_id = p.id
      and x.tag = rs.tag
      and x.model_version = rs.model_version
);

-- 7. Health-history demo (insurance guide stage 1): two Maltese of the same age owned by the same user, with different
-- health records, so turning on "진료 기록 반영" visibly changes the result (두부: 슬개골+치과, 구름: 피부).
-- Visit dates are relative to the load date so they stay inside the 24-month window and the 12-month "recent" window.
insert into pets (owner_id, breed_id, name, gender, birth_date, microchip_number, notes, photo_url, created_at, updated_at)
select u.id, pb.id, p.name, p.gender, p.birth_date, p.microchip_number, p.notes, null, now(6), now(6)
from (
    select 'haeun.jung@example.com' as email, '두부' as name, 'MALE' as gender, date '2023-09-01' as birth_date,
           'DEV-CHIP-0009' as microchip_number, '로컬 시드: 진료 기록 반영 비교용(슬개골·치과 진료 이력)' as notes
    union all select 'haeun.jung@example.com', '구름', 'FEMALE', date '2023-09-01',
           'DEV-CHIP-0010', '로컬 시드: 진료 기록 반영 비교용(피부 진료 이력)'
) p
join users u on u.email = p.email and u.deleted_at is null
join (select code, min(id) as id from pet_types where deleted_at is null group by code) pt on pt.code = 'DOG'
join (select type_id, name, min(id) as id from pet_breeds where deleted_at is null group by type_id, name) pb
  on pb.type_id = pt.id and pb.name = '말티즈'
where not exists (
    select 1 from pets x where x.owner_id = u.id and x.microchip_number = p.microchip_number
);

insert into pet_health_records (pet_id, author_id, visit_date, clinic_name, diagnosis, treatment, prescription, created_at, updated_at)
select p.id, u.id, date_sub(curdate(), interval h.days_ago day), h.clinic_name, h.diagnosis, h.treatment, h.prescription, now(6), now(6)
from (
    select 'DEV-CHIP-0009' as chip, 60 as days_ago, '연수가상동물병원' as clinic_name,
           '슬개골 탈구 1~2기 의심, 경과 관찰' as diagnosis, '관절 보호 및 체중 관리 안내' as treatment, '관절 보조제 참고 안내' as prescription
    union all select 'DEV-CHIP-0009', 200, '연수가상동물병원',
           '치석 및 치은염', '스케일링 상담', '없음'
    union all select 'DEV-CHIP-0010', 45, '연수가상동물병원',
           '아토피성 피부염 의심', '약용 샴푸 및 보습 관리', '외용 세정액'
) h
join pets p on p.microchip_number = h.chip and p.deleted_at is null
join users u on u.email = 'haeun.jung@example.com' and u.deleted_at is null
where not exists (
    select 1 from pet_health_records x
    where x.pet_id = p.id and x.clinic_name = h.clinic_name and x.diagnosis = h.diagnosis
);

-- 8. Registered insurance demo (insurance guide stage 3, coverage gap): the same two Maltese as section 7, so the gap differs.
--    두부: registered product DEMO-DOG-1 started 20 days before the load date. Its terms state a 30-day waiting period, so its
--          covered items show as "대기기간 중" (the date is relative; rerun the seed on a clean database to see it again).
--    구름: free-form policy typed by the owner (fictional names), 400 days old, covering 상해·수술비·피부 질환. Its waiting
--          period cannot be known, so covered items are marked "대기기간 확인 불가".
insert into pet_insurance_policies (pet_id, product_id, insurer_name, product_name, start_date, status, created_at, updated_at)
select p.id, ip.id, null, null, date_sub(curdate(), interval 20 day), 'ACTIVE', now(6), now(6)
from pets p
join insurance_products ip on ip.plan_code = 'DEMO-DOG-1' and ip.deleted_at is null
where p.microchip_number = 'DEV-CHIP-0009' and p.deleted_at is null
  and not exists (select 1 from pet_insurance_policies x where x.pet_id = p.id and x.product_id = ip.id and x.deleted_at is null);

insert into pet_insurance_policies (pet_id, product_id, insurer_name, product_name, start_date, status, created_at, updated_at)
select p.id, null, '예시 직접입력 보험사', '예시 직접입력 펫보험', date_sub(curdate(), interval 400 day), 'ACTIVE', now(6), now(6)
from pets p
where p.microchip_number = 'DEV-CHIP-0010' and p.deleted_at is null
  and not exists (select 1 from pet_insurance_policies x where x.pet_id = p.id and x.product_id is null
                  and x.product_name = '예시 직접입력 펫보험' and x.deleted_at is null);

-- Covered items: defaults from the registered product's coverages (두부), typed selection (구름).
insert into pet_insurance_policy_coverages (policy_id, coverage_item_id, created_at, updated_at)
select pol.id, pc.coverage_item_id, now(6), now(6)
from pet_insurance_policies pol
join pets p on p.id = pol.pet_id and p.microchip_number = 'DEV-CHIP-0009' and p.deleted_at is null
join insurance_product_coverages pc on pc.product_id = pol.product_id and pc.deleted_at is null
where pol.deleted_at is null
  and not exists (select 1 from pet_insurance_policy_coverages x where x.policy_id = pol.id and x.coverage_item_id = pc.coverage_item_id);

insert into pet_insurance_policy_coverages (policy_id, coverage_item_id, created_at, updated_at)
select pol.id, ci.id, now(6), now(6)
from pet_insurance_policies pol
join pets p on p.id = pol.pet_id and p.microchip_number = 'DEV-CHIP-0010' and p.deleted_at is null
join coverage_items ci on ci.code in ('ACCIDENT', 'SURGERY', 'SKIN') and ci.deleted_at is null
where pol.deleted_at is null and pol.product_id is null
  and not exists (select 1 from pet_insurance_policy_coverages x where x.policy_id = pol.id and x.coverage_item_id = ci.id);
