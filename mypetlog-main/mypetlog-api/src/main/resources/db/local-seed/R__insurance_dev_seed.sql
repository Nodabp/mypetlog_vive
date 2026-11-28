-- Local development seed for the insurance recommendation (loaded only when spring.flyway.locations includes
-- classpath:db/local-seed, i.e. the "local" profile). Never part of a production migration run.
-- Everything is fictional or illustrative: the insurer and products do not exist, the URLs are reserved
-- example domains, and the breed risk tags are sample data that still needs veterinary source review.
-- Idempotent: every statement skips rows that already exist.

-- Sample breeds (only when the matching pet type exists).
insert into pet_breeds (type_id, name, size_group, created_at, updated_at)
select t.id, b.name, b.size_group, now(6), now(6)
from (select 'DOG' as type_code, '말티즈' as name, 'SMALL' as size_group
      union all select 'DOG', '포메라니안', 'SMALL'
      union all select 'DOG', '푸들', 'SMALL'
      union all select 'DOG', '골든 리트리버', 'LARGE'
      union all select 'CAT', '코리안 숏헤어', 'SMALL'
      union all select 'CAT', '페르시안', 'SMALL'
      union all select 'CAT', '브리티시 숏헤어', 'SMALL') b
join pet_types t on t.code = b.type_code and t.deleted_at is null
where not exists (select 1 from pet_breeds x where x.type_id = t.id and x.name = b.name);

-- Breed risk tags (sample data).
insert into breed_risk_tags (breed_id, risk_tag, coverage_item_id, importance, source_note, created_at, updated_at)
select pb.id, r.risk_tag, ci.id, r.importance, '개발용 예시 데이터 - 수의학 자료 검수 전', now(6), now(6)
from (select '말티즈' as breed, '슬개골' as risk_tag, 'PATELLA' as code, 'HIGH' as importance
      union all select '말티즈', '치과', 'DENTAL', 'MEDIUM'
      union all select '말티즈', '안과', 'EYE', 'MEDIUM'
      union all select '포메라니안', '슬개골', 'PATELLA', 'HIGH'
      union all select '포메라니안', '기관허탈', 'RESPIRATORY', 'MEDIUM'
      union all select '포메라니안', '치과', 'DENTAL', 'MEDIUM'
      union all select '푸들', '슬개골', 'PATELLA', 'HIGH'
      union all select '푸들', '피부', 'SKIN', 'MEDIUM'
      union all select '푸들', '안과', 'EYE', 'MEDIUM'
      union all select '골든 리트리버', '고관절', 'JOINT', 'HIGH'
      union all select '골든 리트리버', '피부', 'SKIN', 'MEDIUM'
      union all select '골든 리트리버', '심장', 'HEART', 'MEDIUM'
      union all select '코리안 숏헤어', '비뇨기', 'URINARY', 'MEDIUM'
      union all select '코리안 숏헤어', '치과', 'DENTAL', 'MEDIUM'
      union all select '페르시안', '호흡기', 'RESPIRATORY', 'HIGH'
      union all select '페르시안', '신장', 'URINARY', 'HIGH'
      union all select '페르시안', '안과', 'EYE', 'MEDIUM'
      union all select '브리티시 숏헤어', '심장', 'HEART', 'HIGH'
      union all select '브리티시 숏헤어', '비뇨기', 'URINARY', 'MEDIUM') r
join pet_breeds pb on pb.name = r.breed and pb.deleted_at is null
join coverage_items ci on ci.code = r.code and ci.deleted_at is null
where not exists (select 1 from breed_risk_tags x
                  where x.breed_id = pb.id and x.risk_tag = r.risk_tag and x.coverage_item_id = ci.id);

-- Fictional products.
insert into insurance_products (name, coverage_detail, exclusions, provider_name, plan_code, active, created_at, updated_at)
select p.name, p.coverage_detail, '예시 데이터입니다. 실제 면책 사항은 공시 자료를 확인하세요.', '가상펫보험(예시)', p.plan_code, 1, now(6), now(6)
from (select '예시 반려견 튼튼케어' as name, '예시: 상해·질병 치료비와 슬개골·관절 보장' as coverage_detail, 'DEMO-DOG-1' as plan_code
      union all select '예시 반려묘 포근케어', '예시: 상해·질병 치료비와 비뇨기·치과·안과 보장', 'DEMO-CAT-1'
      union all select '예시 올케어 플랜', '예시: 강아지·고양이 공통 기본 보장', 'DEMO-ALL-1') p
where not exists (select 1 from insurance_products x where x.plan_code = p.plan_code);

insert into insurance_product_terms (product_id, target_species, min_join_age_months, max_join_age_months, renewal_limit_age_years,
                                     monthly_premium_from_amount, monthly_premium_from_currency, premium_basis,
                                     coverage_rate_percent, deductible_amount, deductible_currency, waiting_period_days,
                                     source_url, source_checked_at, review_status, created_at, updated_at)
select ip.id, t.target_species, t.min_age, t.max_age, t.renewal, t.premium, 'KRW', t.basis,
       t.rate, t.deductible, 'KRW', t.waiting, t.url, t.checked, 'PUBLISHED', now(6), now(6)
from (select 'DEMO-DOG-1' as plan_code, 'DOG' as target_species, 2 as min_age, 96 as max_age, 15 as renewal,
             32000 as premium, '예시: 3세 소형견 기준' as basis, 70 as rate, 20000 as deductible, 30 as waiting,
             'https://example.invalid/insurance/demo-dog-1' as url, date '2026-11-01' as checked
      union all select 'DEMO-CAT-1', 'CAT', 2, 120, 15, 28000, '예시: 3세 고양이 기준', 80, 10000, 14,
             'https://example.invalid/insurance/demo-cat-1', date '2026-11-01'
      union all select 'DEMO-ALL-1', 'BOTH', 0, 84, 12, 21000, '예시: 3세 기준', 50, 50000, 60,
             'https://example.invalid/insurance/demo-all-1', date '2026-03-01') t
join insurance_products ip on ip.plan_code = t.plan_code
where not exists (select 1 from insurance_product_terms x where x.product_id = ip.id);

insert into insurance_product_coverages (product_id, coverage_item_id, created_at, updated_at)
select ip.id, ci.id, now(6), now(6)
from (select 'DEMO-DOG-1' as plan_code, 'ACCIDENT' as code
      union all select 'DEMO-DOG-1', 'SURGERY' union all select 'DEMO-DOG-1', 'HOSPITALIZATION'
      union all select 'DEMO-DOG-1', 'OUTPATIENT' union all select 'DEMO-DOG-1', 'PATELLA' union all select 'DEMO-DOG-1', 'JOINT'
      union all select 'DEMO-CAT-1', 'ACCIDENT' union all select 'DEMO-CAT-1', 'SURGERY' union all select 'DEMO-CAT-1', 'HOSPITALIZATION'
      union all select 'DEMO-CAT-1', 'URINARY' union all select 'DEMO-CAT-1', 'DENTAL' union all select 'DEMO-CAT-1', 'EYE'
      union all select 'DEMO-CAT-1', 'RESPIRATORY'
      union all select 'DEMO-ALL-1', 'ACCIDENT' union all select 'DEMO-ALL-1', 'SURGERY' union all select 'DEMO-ALL-1', 'HOSPITALIZATION'
      union all select 'DEMO-ALL-1', 'OUTPATIENT' union all select 'DEMO-ALL-1', 'SKIN' union all select 'DEMO-ALL-1', 'HEART') c
join insurance_products ip on ip.plan_code = c.plan_code
join coverage_items ci on ci.code = c.code
where not exists (select 1 from insurance_product_coverages x where x.product_id = ip.id and x.coverage_item_id = ci.id);
