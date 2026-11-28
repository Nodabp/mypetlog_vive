-- Local development seed for community boards and secondhand market (8 tables).
-- Loaded ONLY in the "local" profile via classpath:db/local-seed (runs after R__01).
-- All posts, comments, market listings, and transactions are fictional test data.
-- Idempotent: every statement skips rows that already exist by natural key.

-- 1. Board categories (4 rows; compatible with scripts/local/reference-data.sql '자유')
insert into board_categories (name, description, created_at, updated_at)
select c.name, c.description, now(6), now(6)
from (
    select '자유' as name, '로컬 개발 기본 게시판' as description
    union all select '질문·건강', '반려동물 건강·양육 Q&A 게시판'
    union all select '정보공유', '산책 코스·검진·생활 정보 공유'
    union all select '일상자랑', '반려동물 일상 기록 게시판'
) c
where not exists (select 1 from board_categories x where x.name = c.name and x.deleted_at is null);

-- 2. Boards (6 rows; view_count/like_count/comment_count aligned with seeded comments & likes)
insert into boards (author_id, category_id, pet_types_id, title, content, view_count, like_count, comment_count, created_at, updated_at)
select u.id, bc.id, pt.id, b.title, b.content, b.view_count, b.like_count, b.comment_count, now(6), now(6)
from (
    select 'minji.kim@example.com' as email, '일상자랑' as cat, 'DOG' as pet_type,
           '[시드] 초코 첫 배냇미용 다녀온 후기' as title,
           '생후 6개월 말티즈 초코가 첫 위생미용과 발바닥 정리를 무사히 마쳤습니다. 미끄럼 방지 패드도 집 거실에 깔아 두었어요.' as content,
           42 as view_count, 3 as like_count, 2 as comment_count
    union all select 'minji.kim@example.com', '질문·건강', 'CAT',
           '[시드] 12살 노령묘 음수량 늘리는 팁 있을까요?',
           '최근 정기 혈액검사에서 수분 섭취를 늘려 보라는 안내를 받았습니다. 습식 급여와 정수기 배치 팁을 나누고 싶습니다.',
           68, 2, 2
    union all select 'junho.park@example.com', '정보공유', 'DOG',
           '[시드] 닥스훈트 허리 부담 줄이는 실내 환경 정리',
           '소파 앞 경사로 설치와 거실 미끄럼방지 매트 배치 후 점프 횟수가 눈에 띄게 줄었습니다. 체중도 매주 기록 중입니다.',
           54, 2, 1
    union all select 'seoyeon.lee@example.com', '자유', 'DOG',
           '[시드] 노령 골든 리트리버 가을 산책 루틴',
           '9살 보리는 아침·저녁 20분씩 평지 위주로 천천히 걷고 있습니다. 관절 부담이 덜한 공원 산책로를 애용합니다.',
           31, 1, 1
    union all select 'doyoon.choi@example.com', '질문·건강', 'DOG',
           '[시드] 단두종 피부 주름 관리 주기는 어떻게 하시나요?',
           '프렌치 불독 몽이의 얼굴 주름을 매일 부드럽게 닦아 주고 있는데, 계절별 보습 관리 경험이 궁금합니다.',
           27, 1, 0
    union all select 'haeun.jung@example.com', '자유', null,
           '[시드] 반려동물 입양 준비 체크리스트 공유',
           '반려동물 맞이 전 기본 용품, 인근 동물병원 확인, 보험 보장 항목 참고 사항을 미리 정리해 보고 있습니다.',
           19, 0, 0
) b
join users u on u.email = b.email and u.deleted_at is null
join (select name, min(id) as id from board_categories where deleted_at is null group by name) bc
  on bc.name = b.cat
left join (select code, min(id) as id from pet_types where deleted_at is null group by code) pt
  on pt.code = b.pet_type
where not exists (
    select 1 from boards x where x.author_id = u.id and x.title = b.title
);

-- 3-A. Board comments - parent comments (4 rows)
insert into board_comments (board_id, author_id, parent_id, content, created_at, updated_at)
select b.id, u.id, null, c.content, now(6), now(6)
from (
    select '[시드] 초코 첫 배냇미용 다녀온 후기' as title, 'junho.park@example.com' as email,
           '첫 미용을 잘 마쳤다니 대견하네요! 발바닥 털 정리만 해줘도 미끄럼이 많이 줄어들더라고요.' as content
    union all select '[시드] 12살 노령묘 음수량 늘리는 팁 있을까요?', 'seoyeon.lee@example.com',
           '저희 집은 물그릇을 방마다 3곳에 넓게 두고 습식에 미지근한 물을 조금씩 섞어 주고 있습니다.'
    union all select '[시드] 닥스훈트 허리 부담 줄이는 실내 환경 정리', 'doyoon.choi@example.com',
           '경사로랑 매트 조합 정말 도움 많이 됩니다. 좋은 정리 감사합니다!'
    union all select '[시드] 노령 골든 리트리버 가을 산책 루틴', 'minji.kim@example.com',
           '평지 위주 짧은 산책이 노령견에게 무리도 덜하고 좋은 루틴이네요.'
) c
join boards b on b.title = c.title and b.deleted_at is null
join users u on u.email = c.email and u.deleted_at is null
where not exists (
    select 1 from board_comments x
    where x.board_id = b.id and x.author_id = u.id and x.parent_id is null and x.content = c.content
);

-- 3-B. Board comments - child replies referencing parent_id (2 rows)
insert into board_comments (board_id, author_id, parent_id, content, created_at, updated_at)
select b.id, u.id, p.id, r.content, now(6), now(6)
from (
    select '[시드] 초코 첫 배냇미용 다녀온 후기' as title,
           '첫 미용을 잘 마쳤다니 대견하네요! 발바닥 털 정리만 해줘도 미끄럼이 많이 줄어들더라고요.' as parent_content,
           'minji.kim@example.com' as email,
           '맞아요! 발바닥 정리 후 거실에서 훨씬 안정적으로 걷네요.' as content
    union all select '[시드] 12살 노령묘 음수량 늘리는 팁 있을까요?',
           '저희 집은 물그릇을 방마다 3곳에 넓게 두고 습식에 미지근한 물을 조금씩 섞어 주고 있습니다.',
           'minji.kim@example.com',
           '물그릇을 여러 곳에 두는 방법 바로 적용해 보겠습니다. 감사합니다!'
) r
join boards b on b.title = r.title and b.deleted_at is null
join board_comments p on p.board_id = b.id and p.parent_id is null and p.content = r.parent_content and p.deleted_at is null
join users u on u.email = r.email and u.deleted_at is null
where not exists (
    select 1 from board_comments x
    where x.board_id = b.id and x.parent_id = p.id and x.author_id = u.id and x.content = r.content
);

-- 4. Board likes (9 rows; matches boards.like_count totals)
insert into board_likes (board_id, user_id, created_at, updated_at)
select b.id, u.id, now(6), now(6)
from (
    select '[시드] 초코 첫 배냇미용 다녀온 후기' as title, 'junho.park@example.com' as email
    union all select '[시드] 초코 첫 배냇미용 다녀온 후기', 'seoyeon.lee@example.com'
    union all select '[시드] 초코 첫 배냇미용 다녀온 후기', 'doyoon.choi@example.com'
    union all select '[시드] 12살 노령묘 음수량 늘리는 팁 있을까요?', 'seoyeon.lee@example.com'
    union all select '[시드] 12살 노령묘 음수량 늘리는 팁 있을까요?', 'haeun.jung@example.com'
    union all select '[시드] 닥스훈트 허리 부담 줄이는 실내 환경 정리', 'minji.kim@example.com'
    union all select '[시드] 닥스훈트 허리 부담 줄이는 실내 환경 정리', 'doyoon.choi@example.com'
    union all select '[시드] 노령 골든 리트리버 가을 산책 루틴', 'minji.kim@example.com'
    union all select '[시드] 단두종 피부 주름 관리 주기는 어떻게 하시나요?', 'junho.park@example.com'
) l
join boards b on b.title = l.title and b.deleted_at is null
join users u on u.email = l.email and u.deleted_at is null
where not exists (
    select 1 from board_likes x where x.board_id = b.id and x.user_id = u.id
);

-- 5. Market products (5 rows; statuses ACTIVE, RESERVED, SOLD, HIDDEN; local seed thumbnails via ${seed_public_base})
insert into market_product (
    seller_id, title, description, amount, currency, condition_grade, status, thumbnail_url, created_at, updated_at
)
select u.id, m.title, m.description, m.amount, 'KRW', m.condition_grade, m.status, m.thumbnail_url, now(6), now(6)
from (
    select 'minji.kim@example.com' as email, '[시드] 강아지 슬링백 이동가방 S사이즈' as title,
           '2회 실내 시착만 한 깨끗한 상태의 소형견용 슬링백입니다. 직거래·택배 모두 가능합니다.' as description,
           18000 as amount, 'A' as condition_grade, 'ACTIVE' as status,
           '${seed_public_base}/seed/market/market-slingbag.jpg' as thumbnail_url
    union all select 'junho.park@example.com', '[시드] 반려견 계단 3단 논슬립 스텝',
           '커버 세탁 완료한 3단 강아지 계단입니다. 소형견·단족견에게 적합한 높이입니다.',
           25000, 'A', 'RESERVED',
           '${seed_public_base}/seed/market/market-pet-step.jpg'
    union all select 'seoyeon.lee@example.com', '[시드] 고양이 자동 급수기 필터 4매 포함',
           '본체 세척 완료 및 미개봉 교체 필터 4매 함께 드립니다.',
           22000, 'B', 'SOLD',
           '${seed_public_base}/seed/market/market-water-fountain.jpg'
    union all select 'doyoon.choi@example.com', '[시드] 대형견 하네스 L사이즈 미사용',
           '사이즈 미스로 택 그대로 보관 중인 미사용 하네스입니다.',
           15000, 'S', 'ACTIVE',
           '${seed_public_base}/seed/market/market-harness.jpg'
    union all select 'haeun.jung@example.com', '[시드] 반려동물 브러시 세트 (임시 숨김)',
           '구성품 확인 후 다시 공개할 예정인 테스트 상품입니다.',
           12000, 'A', 'HIDDEN',
           null
) m
join users u on u.email = m.email and u.deleted_at is null
where not exists (
    select 1 from market_product x where x.seller_id = u.id and x.title = m.title
);

update market_product mp
join (
    select '[시드] 강아지 슬링백 이동가방 S사이즈' as title, '${seed_public_base}/seed/market/market-slingbag.jpg' as url
    union all select '[시드] 반려견 계단 3단 논슬립 스텝', '${seed_public_base}/seed/market/market-pet-step.jpg'
    union all select '[시드] 고양이 자동 급수기 필터 4매 포함', '${seed_public_base}/seed/market/market-water-fountain.jpg'
    union all select '[시드] 대형견 하네스 L사이즈 미사용', '${seed_public_base}/seed/market/market-harness.jpg'
) img on img.title = mp.title
set mp.thumbnail_url = img.url
where mp.thumbnail_url is null;

-- 6. Market comments (5 rows)
insert into market_comments (product_id, author_id, content, created_at, updated_at)
select mp.id, u.id, c.content, now(6), now(6)
from (
    select '[시드] 강아지 슬링백 이동가방 S사이즈' as title, 'doyoon.choi@example.com' as email,
           '어깨끈 길이 조절이 가능한 모델인가요?' as content
    union all select '[시드] 강아지 슬링백 이동가방 S사이즈', 'minji.kim@example.com',
           '네, 버클로 길이 조절 가능하며 안쪽에 안전고리도 있습니다.'
    union all select '[시드] 반려견 계단 3단 논슬립 스텝', 'minji.kim@example.com',
           '거래 예약 문의드립니다. 주말 직거래 가능할까요?'
    union all select '[시드] 고양이 자동 급수기 필터 4매 포함', 'junho.park@example.com',
           '안전하게 잘 받아서 작동 확인했습니다. 감사합니다!'
    union all select '[시드] 대형견 하네스 L사이즈 미사용', 'seoyeon.lee@example.com',
           '가슴둘레 최대 몇 cm까지 맞는지 알 수 있을까요?'
) c
join market_product mp on mp.title = c.title and mp.deleted_at is null
join users u on u.email = c.email and u.deleted_at is null
where not exists (
    select 1 from market_comments x where x.product_id = mp.id and x.author_id = u.id and x.content = c.content
);

-- 7. Market favorites (5 rows)
insert into market_favorites (product_id, user_id, created_at, updated_at)
select mp.id, u.id, now(6), now(6)
from (
    select '[시드] 강아지 슬링백 이동가방 S사이즈' as title, 'doyoon.choi@example.com' as email
    union all select '[시드] 강아지 슬링백 이동가방 S사이즈', 'haeun.jung@example.com'
    union all select '[시드] 반려견 계단 3단 논슬립 스텝', 'minji.kim@example.com'
    union all select '[시드] 대형견 하네스 L사이즈 미사용', 'seoyeon.lee@example.com'
    union all select '[시드] 고양이 자동 급수기 필터 4매 포함', 'minji.kim@example.com'
) f
join market_product mp on mp.title = f.title and mp.deleted_at is null
join users u on u.email = f.email and u.deleted_at is null
where not exists (
    select 1 from market_favorites x where x.product_id = mp.id and x.user_id = u.id
);

-- 8. Market transactions (4 rows; statuses REQUESTED, CONFIRMED, COMPLETED, CANCELED)
insert into market_transactions (product_id, buyer_id, amount, currency, status, note, created_at, updated_at)
select mp.id, u.id, t.amount, 'KRW', t.status, t.note, now(6), now(6)
from (
    select '[시드] 고양이 자동 급수기 필터 4매 포함' as title, 'junho.park@example.com' as email,
           22000 as amount, 'COMPLETED' as status, '[DEV-MTX-01] 택배 수령 및 거래 완료' as note
    union all select '[시드] 반려견 계단 3단 논슬립 스텝', 'minji.kim@example.com',
           25000, 'CONFIRMED', '[DEV-MTX-02] 주말 직거래 약속 확정'
    union all select '[시드] 강아지 슬링백 이동가방 S사이즈', 'doyoon.choi@example.com',
           18000, 'REQUESTED', '[DEV-MTX-03] 구매 요청 접수'
    union all select '[시드] 대형견 하네스 L사이즈 미사용', 'haeun.jung@example.com',
           15000, 'CANCELED', '[DEV-MTX-04] 사이즈 확인 후 구매 취소'
) t
join market_product mp on mp.title = t.title and mp.deleted_at is null
join users u on u.email = t.email and u.deleted_at is null
where not exists (
    select 1 from market_transactions x where x.product_id = mp.id and x.buyer_id = u.id and x.note = t.note
);
