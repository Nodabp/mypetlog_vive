-- Cleanup SQL for EXISTING local development DBs only (NOT a Flyway migration).
-- Removes ONLY the 19 unverified breed_risk_tags and 7 legacy pet_breeds previously inserted
-- by the initial R__insurance_dev_seed.sql before V4 was introduced.
-- Safety:
--   1) Matches exact natural keys + legacy source_note/size_group.
--   2) Never deletes any pet_breeds row referenced by existing rows in `pets`.
--   3) Reports any referenced legacy breeds so operators can inspect them manually.

-- Step 1: Report legacy breeds currently referenced by `pets` (these will NOT be deleted).
select pb.id as breed_id, pt.code as type_code, pb.name as breed_name, pb.size_group, count(p.id) as referencing_pets
from pet_breeds pb
join pet_types pt on pt.id = pb.type_id
join pets p on p.breed_id = pb.id
where (pt.code = 'DOG' and pb.name in ('말티즈', '포메라니안', '푸들') and pb.size_group = 'SMALL')
   or (pt.code = 'DOG' and pb.name = '골든 리트리버' and pb.size_group = 'LARGE')
   or (pt.code = 'CAT' and pb.name in ('코리안 숏헤어', '페르시안', '브리티시 숏헤어') and pb.size_group = 'SMALL')
group by pb.id, pt.code, pb.name, pb.size_group;

-- Step 2: Delete ONLY the exact 19 unverified legacy breed_risk_tags by natural key + legacy source_note.
delete brt
from breed_risk_tags brt
join pet_breeds pb on pb.id = brt.breed_id
join pet_types pt on pt.id = pb.type_id
join coverage_items ci on ci.id = brt.coverage_item_id
join (
    select 'DOG' as type_code, '말티즈' as breed, '슬개골' as risk_tag, 'PATELLA' as code
    union all select 'DOG', '말티즈', '치과', 'DENTAL'
    union all select 'DOG', '말티즈', '안과', 'EYE'
    union all select 'DOG', '포메라니안', '슬개골', 'PATELLA'
    union all select 'DOG', '포메라니안', '기관허탈', 'RESPIRATORY'
    union all select 'DOG', '포메라니안', '치과', 'DENTAL'
    union all select 'DOG', '푸들', '슬개골', 'PATELLA'
    union all select 'DOG', '푸들', '피부', 'SKIN'
    union all select 'DOG', '푸들', '안과', 'EYE'
    union all select 'DOG', '골든 리트리버', '고관절', 'JOINT'
    union all select 'DOG', '골든 리트리버', '피부', 'SKIN'
    union all select 'DOG', '골든 리트리버', '심장', 'HEART'
    union all select 'CAT', '코리안 숏헤어', '비뇨기', 'URINARY'
    union all select 'CAT', '코리안 숏헤어', '치과', 'DENTAL'
    union all select 'CAT', '페르시안', '호흡기', 'RESPIRATORY'
    union all select 'CAT', '페르시안', '신장', 'URINARY'
    union all select 'CAT', '페르시안', '안과', 'EYE'
    union all select 'CAT', '브리티시 숏헤어', '심장', 'HEART'
    union all select 'CAT', '브리티시 숏헤어', '비뇨기', 'URINARY'
) legacy
  on legacy.type_code = pt.code
 and legacy.breed = pb.name
 and legacy.risk_tag = brt.risk_tag
 and legacy.code = ci.code
where brt.source_note = '개발용 예시 데이터 - 수의학 자료 검수 전';

-- Step 3: Delete ONLY unreferenced legacy pet_breeds (exact natural key + legacy size_group).
delete pb
from pet_breeds pb
join pet_types pt on pt.id = pb.type_id
join (
    select 'DOG' as type_code, '말티즈' as name, 'SMALL' as size_group
    union all select 'DOG', '포메라니안', 'SMALL'
    union all select 'DOG', '푸들', 'SMALL'
    union all select 'DOG', '골든 리트리버', 'LARGE'
    union all select 'CAT', '코리안 숏헤어', 'SMALL'
    union all select 'CAT', '페르시안', 'SMALL'
    union all select 'CAT', '브리티시 숏헤어', 'SMALL'
) legacy
  on legacy.type_code = pt.code
 and legacy.name = pb.name
 and legacy.size_group = pb.size_group
where not exists (select 1 from pets p where p.breed_id = pb.id)
  and not exists (select 1 from breed_risk_tags brt where brt.breed_id = pb.id);
