-- Local development seed for vendors, support services, prices, and reservations (9 tables).
-- Loaded ONLY in the "local" profile via classpath:db/local-seed (runs after R__01, before R__04).
-- All business names, emails (@example.com), phone numbers (02-0000-xxxx), addresses, and URLs are fictional.
-- Idempotent: every statement skips rows that already exist by natural key.

-- 1. Vendors (5 rows: hospitals, grooming salons, and shop suppliers referenced by R__04)
insert into vendor (
    name, type, approved, email, phone, homepage_url, description,
    country, state, city, street, zip_code, latitude, longitude, created_at, updated_at
)
select v.name, v.type, v.approved, v.email, v.phone, v.homepage_url, v.description,
       'KR', v.state, v.city, v.street, v.zip_code, v.lat, v.lng, now(6), now(6)
from (
    select '마포예시동물병원' as name, 'HOSPITAL' as type, 1 as approved,
           'mapo-vet@example.com' as email, '02-0000-1001' as phone,
           'https://example.invalid/vendors/mapo-vet' as homepage_url,
           '소형견·반려묘 기초 검진 및 예방접종 중심 가상 동물병원' as description,
           '서울특별시' as state, '마포구' as city, '예시로 110, 2층' as street, '04002' as zip_code,
           37.5547 as lat, 126.9207 as lng
    union all select '분당가상동물의료센터', 'HOSPITAL', 1,
           'bundang-vet@example.com', '031-000-1002',
           'https://example.invalid/vendors/bundang-vet',
           '정형·안과·시니어 건강검진 특화 가상 동물의료센터',
           '경기도', '성남시 분당구', '가상중앙로 310, 3층', '13502',
           37.3827, 127.1189
    union all select '마포예시펫살롱', 'GROOMING', 1,
           'mapo-salon@example.com', '02-0000-1003',
           'https://example.invalid/vendors/mapo-salon',
           '저스트레스 1:1 예약제 가상 반려동물 미용실',
           '서울특별시', '마포구', '예시로 125, 1층', '04003',
           37.5561, 126.9231
    union all select '행복펫 용품스토어(예시)', 'SHOP', 1,
           'happy-shop@example.com', '02-0000-1004',
           'https://example.invalid/vendors/happy-shop',
           '사료·간식 중심 로컬 테스트용 가상 입점사',
           '서울특별시', '영등포구', '샘플대로 215, 4층', '07202',
           37.5264, 126.8962
    union all select '포근펫 리빙샵(예시)', 'SHOP', 1,
           'pogeun-living@example.com', '051-000-1005',
           'https://example.invalid/vendors/pogeun-living',
           '관절매트·스크래처·치과용품 가상 입점사',
           '부산광역시', '해운대구', '테스트해변로 420, 2층', '48002',
           35.1631, 129.1635
) v
where not exists (select 1 from vendor x where x.email = v.email);

-- 2. Vendor files (4 rows; 3 local seed JPGs via ${seed_public_base} + 1 PDF placeholder)
update vendor_files vf
join vendor v on v.id = vf.vendor_id
join (
    select 'mapo-vet@example.com' as email, 'https://example.invalid/assets/vendors/mapo-vet-01.jpg' as old_url,
           '진료실 안내 이미지(예시)' as label, 'image/jpeg' as content_type, '${seed_public_base}/seed/vendors/vendor-mapo-vet.jpg' as new_url
    union all select 'bundang-vet@example.com', 'https://example.invalid/assets/vendors/bundang-vet-guide.pdf',
           '대기 라운지 안내 이미지(예시)', 'image/jpeg', '${seed_public_base}/seed/vendors/vendor-bundang-vet.jpg'
    union all select 'mapo-salon@example.com', 'https://example.invalid/assets/vendors/mapo-salon-01.jpg',
           '미용실 내부 전경(예시)', 'image/jpeg', '${seed_public_base}/seed/vendors/vendor-mapo-salon.jpg'
) m on m.email = v.email and vf.file_url = m.old_url
set vf.label = m.label, vf.content_type = m.content_type, vf.file_url = m.new_url;

insert into vendor_files (vendor_id, label, content_type, file_url, created_at, updated_at)
select v.id, f.label, f.content_type, f.file_url, now(6), now(6)
from (
    select 'mapo-vet@example.com' as email, '진료실 안내 이미지(예시)' as label,
           'image/jpeg' as content_type, '${seed_public_base}/seed/vendors/vendor-mapo-vet.jpg' as file_url
    union all select 'bundang-vet@example.com', '대기 라운지 안내 이미지(예시)',
           'image/jpeg', '${seed_public_base}/seed/vendors/vendor-bundang-vet.jpg'
    union all select 'mapo-salon@example.com', '미용실 내부 전경(예시)',
           'image/jpeg', '${seed_public_base}/seed/vendors/vendor-mapo-salon.jpg'
    union all select 'happy-shop@example.com', '입점 소개 브로슈어(예시)',
           'application/pdf', 'https://example.invalid/assets/vendors/happy-shop-intro.pdf'
) f
join vendor v on v.email = f.email and v.deleted_at is null
where not exists (
    select 1 from vendor_files x where x.vendor_id = v.id and x.label = f.label
);

-- 3. Vendor reviews (5 rows)
insert into vendor_reviews (user_id, vendor_id, rating, content, created_at, updated_at)
select u.id, v.id, r.rating, r.content, now(6), now(6)
from (
    select 'minji.kim@example.com' as user_email, 'mapo-vet@example.com' as vendor_email, 5 as rating,
           '예방접종 일정과 기초 검진 결과를 차분하게 설명해 주셔서 좋았습니다.' as content
    union all select 'junho.park@example.com', 'bundang-vet@example.com', 5,
           '닥스훈트 허리 관리 주의사항을 구체적으로 안내받았습니다.'
    union all select 'minji.kim@example.com', 'mapo-salon@example.com', 4,
           '어린 강아지 배냇미용을 꼼꼼하고 부드럽게 진행해 주셨습니다.'
    union all select 'seoyeon.lee@example.com', 'bundang-vet@example.com', 4,
           '노령견 정기 혈액검사 결과를 이해하기 쉽게 정리해 주셨습니다.'
    union all select 'doyoon.choi@example.com', 'mapo-vet@example.com', 4,
           '대기 시간이 짧고 피부 세정 안내가 친절했습니다.'
) r
join users u on u.email = r.user_email and u.deleted_at is null
join vendor v on v.email = r.vendor_email and v.deleted_at is null
where not exists (
    select 1 from vendor_reviews x where x.user_id = u.id and x.vendor_id = v.id
);

-- 4. Support categories (4 rows)
insert into support_categories (name, description, created_at, updated_at)
select c.name, c.description, now(6), now(6)
from (
    select '건강검진' as name, '기초·시니어 반려동물 정기 건강검진 서비스' as description
    union all select '예방접종', '연령별 종합백신·광견병·심장사상충 예방'
    union all select '미용·그루밍', '목욕·위생미용·전체 가위컷 및 스파 케어'
    union all select '재활·상담', '관절·척추 체중관리 및 행동·영양 상담'
) c
where not exists (select 1 from support_categories x where x.name = c.name and x.deleted_at is null);

-- 5. Supports (6 rows)
insert into supports (category_id, name, unit, description, created_at, updated_at)
select sc.id, s.name, s.unit, s.description, now(6), now(6)
from (
    select '건강검진' as cat, '소형견·고양이 기초 건강검진' as name, '1회' as unit, '신체검사·기초 혈액검사 포함 기본 검진' as description
    union all select '건강검진', '시니어 종합 건강검진', '1회', '혈액·방사선·심장·신장 수치 종합 점검'
    union all select '예방접종', '종합백신 접종', '1회', '연령별 기초·추가 종합백신 접종'
    union all select '미용·그루밍', '소형견 위생·목욕 패키지', '1회', '발바닥·항문낭·귀 세정 및 저자극 목욕'
    union all select '미용·그루밍', '반려묘 무마취 부분 미용', '1회', '노령묘·장모묘 스트레스 최소화 부분 케어'
    union all select '재활·상담', '정형·관절 관리 상담', '30분', '슬개골·고관절·척추 생활환경 점검 상담'
) s
join support_categories sc on sc.name = s.cat and sc.deleted_at is null
where not exists (select 1 from supports x where x.category_id = sc.id and x.name = s.name);

-- 6. Vendor supports (6 rows)
insert into vendor_supports (vendor_id, support_id, note, created_at, updated_at)
select v.id, s.id, vs.note, now(6), now(6)
from (
    select 'mapo-vet@example.com' as vendor_email, '소형견·고양이 기초 건강검진' as support_name, '평일·토요일 사전 예약 가능' as note
    union all select 'mapo-vet@example.com', '종합백신 접종', '접종 수첩 지참 권장'
    union all select 'bundang-vet@example.com', '시니어 종합 건강검진', '검진 전 8시간 금식 안내'
    union all select 'bundang-vet@example.com', '정형·관절 관리 상담', '보행 영상 지참 시 참고 가능'
    union all select 'mapo-salon@example.com', '소형견 위생·목욕 패키지', '10kg 미만 기준'
    union all select 'mapo-salon@example.com', '반려묘 무마취 부분 미용', '사전 컨디션 확인 후 진행'
) vs
join vendor v on v.email = vs.vendor_email and v.deleted_at is null
join supports s on s.name = vs.support_name and s.deleted_at is null
where not exists (
    select 1 from vendor_supports x where x.vendor_id = v.id and x.support_id = s.id
);

-- 7. Support prices (6 rows)
insert into support_prices (vendor_support_id, price_option, amount, currency, active, created_at, updated_at)
select vs.id, sp.price_option, sp.amount, 'KRW', 1, now(6), now(6)
from (
    select 'mapo-vet@example.com' as vendor_email, '소형견·고양이 기초 건강검진' as support_name, '기본 패키지' as price_option, 85000 as amount
    union all select 'mapo-vet@example.com', '종합백신 접종', '1회 기준', 35000
    union all select 'bundang-vet@example.com', '시니어 종합 건강검진', '시니어 정밀', 220000
    union all select 'bundang-vet@example.com', '정형·관절 관리 상담', '30분 상담', 40000
    union all select 'mapo-salon@example.com', '소형견 위생·목욕 패키지', '5kg 미만', 45000
    union all select 'mapo-salon@example.com', '반려묘 무마취 부분 미용', '부분 케어', 55000
) sp
join vendor v on v.email = sp.vendor_email and v.deleted_at is null
join supports s on s.name = sp.support_name and s.deleted_at is null
join vendor_supports vs on vs.vendor_id = v.id and vs.support_id = s.id and vs.deleted_at is null
where not exists (
    select 1 from support_prices x where x.vendor_support_id = vs.id and x.price_option = sp.price_option
);

-- 8. Reservations (5 rows; statuses: COMPLETED, CONFIRMED, REQUESTED, CANCELED)
insert into reservations (pet_id, vendor_id, support_id, start_at, end_at, status, memo, created_at, updated_at)
select p.id, v.id, s.id, r.start_at, r.end_at, r.status, r.memo, now(6), now(6)
from (
    select 'DEV-CHIP-0001' as chip, 'mapo-vet@example.com' as vendor_email, '종합백신 접종' as support_name,
           timestamp '2026-11-10 10:00:00' as start_at, timestamp '2026-11-10 10:30:00' as end_at,
           'COMPLETED' as status, '[DEV-RES-01] 초코 종합백신 추가 접종' as memo
    union all select 'DEV-CHIP-0002', 'bundang-vet@example.com', '시니어 종합 건강검진',
           timestamp '2026-12-03 11:00:00', timestamp '2026-12-03 12:30:00',
           'CONFIRMED', '[DEV-RES-02] 나비 정기 시니어 검진 예약'
    union all select 'DEV-CHIP-0004', 'bundang-vet@example.com', '정형·관절 관리 상담',
           timestamp '2026-12-05 15:00:00', timestamp '2026-12-05 15:30:00',
           'REQUESTED', '[DEV-RES-03] 코코 허리 체중관리 상담 요청'
    union all select 'DEV-CHIP-0001', 'mapo-salon@example.com', '소형견 위생·목욕 패키지',
           timestamp '2026-12-07 14:00:00', timestamp '2026-12-07 15:00:00',
           'CONFIRMED', '[DEV-RES-04] 초코 위생미용 예약'
    union all select 'DEV-CHIP-0005', 'mapo-salon@example.com', '반려묘 무마취 부분 미용',
           timestamp '2026-11-18 16:00:00', timestamp '2026-11-18 17:00:00',
           'CANCELED', '[DEV-RES-05] 일정 변경으로 사전 취소'
) r
join pets p on p.microchip_number = r.chip and p.deleted_at is null
join vendor v on v.email = r.vendor_email and v.deleted_at is null
join supports s on s.name = r.support_name and s.deleted_at is null
where not exists (
    select 1 from reservations x where x.pet_id = p.id and x.start_at = r.start_at and x.vendor_id = v.id
);

-- 9. Reservation status logs (5 rows)
insert into reservation_status_logs (reservation_id, actor_id, from_status, to_status, changed_at, reason, created_at, updated_at)
select res.id, u.id, l.from_status, l.to_status, l.changed_at, l.reason, now(6), now(6)
from (
    select '[DEV-RES-01] 초코 종합백신 추가 접종' as memo, 'admin@example.com' as actor_email,
           'REQUESTED' as from_status, 'CONFIRMED' as to_status,
           timestamp '2026-11-08 09:30:00' as changed_at, '병원 예약 확정 처리' as reason
    union all select '[DEV-RES-01] 초코 종합백신 추가 접종', 'admin@example.com',
           'CONFIRMED', 'COMPLETED',
           timestamp '2026-11-10 10:35:00', '접종 완료 확인'
    union all select '[DEV-RES-02] 나비 정기 시니어 검진 예약', 'admin@example.com',
           'REQUESTED', 'CONFIRMED',
           timestamp '2026-11-26 14:00:00', '시니어 검진 일정 확정'
    union all select '[DEV-RES-04] 초코 위생미용 예약', 'admin@example.com',
           'REQUESTED', 'CONFIRMED',
           timestamp '2026-11-27 11:20:00', '미용실 타임슬롯 확정'
    union all select '[DEV-RES-05] 일정 변경으로 사전 취소', 'junho.park@example.com',
           'REQUESTED', 'CANCELED',
           timestamp '2026-11-17 18:10:00', '보호자 일정 변경 취소'
) l
join reservations res on res.memo = l.memo and res.deleted_at is null
join users u on u.email = l.actor_email and u.deleted_at is null
where not exists (
    select 1 from reservation_status_logs x
    where x.reservation_id = res.id and x.from_status = l.from_status and x.to_status = l.to_status
);
