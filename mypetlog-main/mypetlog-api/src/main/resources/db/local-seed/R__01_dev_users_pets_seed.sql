-- Local development seed for users, roles, addresses, terms, pets, health records, and beauty records.
-- Loaded ONLY in the "local" profile via classpath:db/local-seed (executes before R__insurance_dev_seed.sql).
-- All names, emails (@example.com), phone numbers, addresses, and clinic/salon names are fictional.
-- Passwords are stored exclusively as BCrypt hashes (plaintext is documented only in docs/LOCAL_DEVELOPMENT.md).
-- Idempotent: every statement skips rows that already exist by natural key.

-- 1. Virtual users (6 rows: 1 admin + 5 regular members; illustrated avatars via ${seed_public_base})
insert into users (email, nickname, password_hash, birth_date, gender, enabled, locked, profile_image_url, created_at, updated_at)
select u.email, u.nickname, '$2a$10$Dht8sgEBptCM6e5CoHthKet4gq3319ZnMva5U68eVaI//tmu.TIzi',
       u.birth_date, u.gender, 1, 0, u.profile_image_url, now(6), now(6)
from (
    select 'admin@example.com' as email, '로컬관리자' as nickname, date '1990-01-15' as birth_date, 'OTHER' as gender, null as profile_image_url
    union all select 'minji.kim@example.com', '민지집사', date '1994-05-12', 'FEMALE', '${seed_public_base}/seed/avatars/avatar-minji.jpg'
    union all select 'junho.park@example.com', '준호보호자', date '1991-09-23', 'MALE', '${seed_public_base}/seed/avatars/avatar-junho.jpg'
    union all select 'seoyeon.lee@example.com', '서연이네', date '1988-11-03', 'FEMALE', '${seed_public_base}/seed/avatars/avatar-seoyeon.jpg'
    union all select 'doyoon.choi@example.com', '도윤펫', date '1995-03-27', 'MALE', null
    union all select 'haeun.jung@example.com', '하은하우스', date '1996-07-19', 'FEMALE', null
) u
where not exists (select 1 from users x where x.email = u.email);

update users u
join (
    select 'minji.kim@example.com' as email, '${seed_public_base}/seed/avatars/avatar-minji.jpg' as url
    union all select 'junho.park@example.com', '${seed_public_base}/seed/avatars/avatar-junho.jpg'
    union all select 'seoyeon.lee@example.com', '${seed_public_base}/seed/avatars/avatar-seoyeon.jpg'
) img on img.email = u.email
set u.profile_image_url = img.url
where u.profile_image_url is null;

-- 2. User roles (7 rows: admin has ADMIN + USER, 5 members have USER)
insert into user_roles (user_id, role_id, created_at, updated_at)
select u.id, r.id, now(6), now(6)
from (
    select 'admin@example.com' as email, 'ADMIN' as role_code
    union all select 'admin@example.com', 'USER'
    union all select 'minji.kim@example.com', 'USER'
    union all select 'junho.park@example.com', 'USER'
    union all select 'seoyeon.lee@example.com', 'USER'
    union all select 'doyoon.choi@example.com', 'USER'
    union all select 'haeun.jung@example.com', 'USER'
) ur
join users u on u.email = ur.email and u.deleted_at is null
join roles r on r.code = ur.role_code and r.deleted_at is null
where not exists (
    select 1 from user_roles x where x.user_id = u.id and x.role_id = r.id
);

-- 3. User addresses (6 rows; fictional addresses & 010-0000-xxxx numbers)
insert into user_addresses (
    user_id, receiver_name, receiver_phone, country, state, city, street, zip_code, delivery_memo, is_default, created_at, updated_at
)
select u.id, a.receiver_name, a.receiver_phone, 'KR', a.state, a.city, a.street, a.zip_code, a.delivery_memo, a.is_default, now(6), now(6)
from (
    select 'minji.kim@example.com' as email, '김민지' as receiver_name, '010-0000-0101' as receiver_phone,
           '서울특별시' as state, '마포구' as city, '예시로 101길 12' as street, '04001' as zip_code,
           '문 앞에 놓아주세요' as delivery_memo, 1 as is_default
    union all select 'minji.kim@example.com', '김민지(직장)', '010-0000-0102',
           '서울특별시', '영등포구', '샘플대로 202, 5층', '07201',
           '경비실 보관 부탁드립니다', 0
    union all select 'junho.park@example.com', '박준호', '010-0000-0103',
           '경기도', '성남시 분당구', '가상중앙로 303, 102동', '13501',
           '배송 전 연락 부탁드립니다', 1
    union all select 'seoyeon.lee@example.com', '이서연', '010-0000-0104',
           '부산광역시', '해운대구', '테스트해변로 404, 305호', '48001',
           '택배함에 보관해 주세요', 1
    union all select 'doyoon.choi@example.com', '최도윤', '010-0000-0105',
           '대전광역시', '유성구', '개발연구로 505, 201호', '34101',
           '부재 시 문 앞 보관', 1
    union all select 'haeun.jung@example.com', '정하은', '010-0000-0106',
           '인천광역시', '연수구', '더미공원로 606, 804호', '21901',
           '문 앞에 놓아주세요', 1
) a
join users u on u.email = a.email and u.deleted_at is null
where not exists (
    select 1 from user_addresses x
    where x.user_id = u.id and x.zip_code = a.zip_code and x.street = a.street
);

-- 4. Terms agreements (8 rows)
insert into terms_agreements (user_id, term_code, version, agreed, created_at, updated_at)
select u.id, t.term_code, t.version, t.agreed, now(6), now(6)
from (
    select 'minji.kim@example.com' as email, 'SERVICE_TOS' as term_code, '1.0' as version, 1 as agreed
    union all select 'minji.kim@example.com', 'PRIVACY_POLICY', '1.0', 1
    union all select 'junho.park@example.com', 'SERVICE_TOS', '1.0', 1
    union all select 'junho.park@example.com', 'PRIVACY_POLICY', '1.0', 1
    union all select 'seoyeon.lee@example.com', 'SERVICE_TOS', '1.0', 1
    union all select 'seoyeon.lee@example.com', 'PRIVACY_POLICY', '1.0', 1
    union all select 'doyoon.choi@example.com', 'SERVICE_TOS', '1.0', 1
    union all select 'haeun.jung@example.com', 'SERVICE_TOS', '1.0', 1
) t
join users u on u.email = t.email and u.deleted_at is null
where not exists (
    select 1 from terms_agreements x
    where x.user_id = u.id and x.term_code = t.term_code and x.version = t.version
);

-- 5. Pets (8 rows covering all insurance rule engine branches: puppy/adult/senior x dog/cat + unknown breed)
insert into pets (owner_id, breed_id, name, gender, birth_date, microchip_number, notes, photo_url, created_at, updated_at)
select u.id, pb.id, p.name, p.gender, p.birth_date, p.microchip_number, p.notes, p.photo_url, now(6), now(6)
from (
    -- 유년 개 (6개월, 말티즈 -> PUPPY + PATELLA/HEART/DENTAL)
    select 'minji.kim@example.com' as email, 'DOG' as type_code, '말티즈' as breed_name,
           '초코' as name, 'MALE' as gender, date '2026-05-15' as birth_date,
           'DEV-CHIP-0001' as microchip_number, '로컬 시드: 유년 소형견 테스트용' as notes,
           '${seed_public_base}/seed/pets/pet-choco.jpg' as photo_url
    -- 노령 고양이 (12세, 코리안 숏헤어 -> SENIOR + DENTAL/URINARY/KIDNEY)
    union all select 'minji.kim@example.com', 'CAT', '코리안 숏헤어(국내 단모 혼종묘)',
           '나비', 'FEMALE', date '2014-06-10',
           'DEV-CHIP-0002', '로컬 시드: 노령 고양이 테스트용',
           '${seed_public_base}/seed/pets/pet-nabi.jpg'
    -- 품종 미지정 (3세, breed_id = NULL -> UNKNOWN species, BOTH 상품만 매칭)
    union all select 'minji.kim@example.com', null, null,
           '별이', 'FEMALE', date '2023-08-20',
           'DEV-CHIP-0003', '로컬 시드: 품종 미지정 테스트용',
           null
    -- 성년 개 (3세, 닥스훈트 -> ADULT + SPINE HIGH / DENTAL MEDIUM)
    union all select 'junho.park@example.com', 'DOG', '닥스훈트',
           '코코', 'MALE', date '2023-09-01',
           'DEV-CHIP-0004', '로컬 시드: 성년 개(척추·디스크 태그) 테스트용',
           '${seed_public_base}/seed/pets/pet-coco.jpg'
    -- 유년 고양이 (8개월, 페르시안 -> PUPPY/Kitten + KIDNEY/EYE/BRACHY/DENTAL/URINARY)
    union all select 'junho.park@example.com', 'CAT', '페르시안',
           '모찌', 'FEMALE', date '2026-03-20',
           'DEV-CHIP-0005', '로컬 시드: 유년 고양이 테스트용',
           '${seed_public_base}/seed/pets/pet-mochi.jpg'
    -- 노령 개 (9세, 골든 리트리버 -> SENIOR + HIP/SKIN/HEART)
    union all select 'seoyeon.lee@example.com', 'DOG', '골든 리트리버',
           '보리', 'MALE', date '2017-04-12',
           'DEV-CHIP-0006', '로컬 시드: 노령 대형견 테스트용',
           '${seed_public_base}/seed/pets/pet-bori.jpg'
    -- 성년 고양이 (4세, 브리티시 숏헤어 -> ADULT + HEART/KIDNEY/URINARY)
    union all select 'seoyeon.lee@example.com', 'CAT', '브리티시 숏헤어',
           '루나', 'FEMALE', date '2022-07-05',
           'DEV-CHIP-0007', '로컬 시드: 성년 고양이 테스트용',
           null
    -- 성년 개 (4세, 프렌치 불독 -> ADULT + BRACHY/SKIN/SPINE/EYE HIGH)
    union all select 'doyoon.choi@example.com', 'DOG', '프렌치 불독',
           '몽이', 'MALE', date '2022-10-18',
           'DEV-CHIP-0008', '로컬 시드: 성년 단두종 개 테스트용',
           '${seed_public_base}/seed/pets/pet-mongi.jpg'
) p
join users u on u.email = p.email and u.deleted_at is null
left join (select code, min(id) as id from pet_types where deleted_at is null group by code) pt
  on pt.code = p.type_code
left join (select type_id, name, min(id) as id from pet_breeds where deleted_at is null group by type_id, name) pb
  on pb.type_id = pt.id and pb.name = p.breed_name
where (p.breed_name is null or pb.id is not null)
  and not exists (
      select 1 from pets x
      where x.owner_id = u.id and x.microchip_number = p.microchip_number
  );

update pets p
join (
    select 'DEV-CHIP-0001' as chip, '${seed_public_base}/seed/pets/pet-choco.jpg' as url
    union all select 'DEV-CHIP-0002', '${seed_public_base}/seed/pets/pet-nabi.jpg'
    union all select 'DEV-CHIP-0004', '${seed_public_base}/seed/pets/pet-coco.jpg'
    union all select 'DEV-CHIP-0005', '${seed_public_base}/seed/pets/pet-mochi.jpg'
    union all select 'DEV-CHIP-0006', '${seed_public_base}/seed/pets/pet-bori.jpg'
    union all select 'DEV-CHIP-0008', '${seed_public_base}/seed/pets/pet-mongi.jpg'
) img on img.chip = p.microchip_number
set p.photo_url = img.url
where p.photo_url is null;

-- 6. Pet health records (6 rows; fictional clinic names and sample records)
insert into pet_health_records (pet_id, author_id, visit_date, clinic_name, diagnosis, treatment, prescription, created_at, updated_at)
select p.id, u.id, h.visit_date, h.clinic_name, h.diagnosis, h.treatment, h.prescription, now(6), now(6)
from (
    select 'DEV-CHIP-0001' as chip, 'minji.kim@example.com' as email, date '2026-09-10' as visit_date,
           '마포예시동물병원' as clinic_name, '기초 예방접종 및 신체검사 정상' as diagnosis,
           '종합백신 4차 접종' as treatment, '심장사상충 예방약 1개월분' as prescription
    union all select 'DEV-CHIP-0002', 'minji.kim@example.com', date '2026-10-05',
           '마포예시동물병원', '노령묘 정기 혈액검사(신장 수치 경계 관찰)',
           '수분 섭취 권장 및 식이 상담', '처방식 샘플 안내'
    union all select 'DEV-CHIP-0004', 'junho.park@example.com', date '2026-08-22',
           '분당가상동물의료센터', '허리·보행 기본 정형 검진 정상',
           '체중 유지 및 계단 이용 자제 안내', '없음'
    union all select 'DEV-CHIP-0005', 'junho.park@example.com', date '2026-10-18',
           '분당가상동물의료센터', '경미한 눈물 분비물 확인',
           '안구 세정 및 각막 염색 검사 정상', '인공눈물 점안액'
    union all select 'DEV-CHIP-0006', 'seoyeon.lee@example.com', date '2026-09-30',
           '해운대샘플동물병원', '노령견 고관절 및 치석 정기 점검',
           '관절 가동성 확인 및 치아 스케일링 상담', '관절 보조제 참고 안내'
    union all select 'DEV-CHIP-0008', 'doyoon.choi@example.com', date '2026-10-12',
           '유성더미동물병원', '경미한 피부 주름 발적',
           '피부 소독 및 보습 관리', '외용 세정액'
) h
join pets p on p.microchip_number = h.chip and p.deleted_at is null
join users u on u.email = h.email and u.deleted_at is null
where not exists (
    select 1 from pet_health_records x
    where x.pet_id = p.id and x.visit_date = h.visit_date and x.clinic_name = h.clinic_name
);

-- 7. Pet beauty records (5 rows; fictional salon names)
insert into pet_beauty_records (pet_id, author_id, service_date, salon_name, style, notes, created_at, updated_at)
select p.id, u.id, b.service_date, b.salon_name, b.style, b.notes, now(6), now(6)
from (
    select 'DEV-CHIP-0001' as chip, 'minji.kim@example.com' as email, date '2026-10-20' as service_date,
           '마포예시펫살롱' as salon_name, '배냇미용·발바닥 정리' as style, '첫 미용이라 스트레스 최소화 진행' as notes
    union all select 'DEV-CHIP-0002', 'minji.kim@example.com', date '2026-09-15',
           '마포예시펫살롱', '부분 위생미용·발톱 정리', '노령묘여서 무마취 단시간 케어'
    union all select 'DEV-CHIP-0005', 'junho.park@example.com', date '2026-10-25',
           '분당샘플그루밍', '장모 엉킴 제거·목욕', '눈 주변 털 깔끔하게 정리'
    union all select 'DEV-CHIP-0006', 'seoyeon.lee@example.com', date '2026-10-08',
           '해운대가상살롱', '대형견 스파 목욕·브러싱', '이중모 속털 정리 완료'
    union all select 'DEV-CHIP-0007', 'seoyeon.lee@example.com', date '2026-10-14',
           '해운대가상살롱', '단모 죽은털 케어·발톱 정리', '건조 시간 짧게 진행'
) b
join pets p on p.microchip_number = b.chip and p.deleted_at is null
join users u on u.email = b.email and u.deleted_at is null
where not exists (
    select 1 from pet_beauty_records x
    where x.pet_id = p.id and x.service_date = b.service_date and x.salon_name = b.salon_name
);
