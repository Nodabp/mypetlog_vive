-- Local development seed for chat, help desk, notifications, favorites, dashboard widgets,
-- system logs/metadata, and synthetic OAuth/revoked token samples (15 tables populated; ftp_recovery_tasks kept at 0).
-- Loaded ONLY in the "local" profile via classpath:db/local-seed (runs after R__01~R__04).
-- Notes:
--   - ftp_recovery_tasks is intentionally NOT seeded (0 rows) so local storage migration/recovery stays clean.
--   - file_uploads uses storage_provider = 'LOCAL:development' (ignored by MigrateLocalStorage.ps1 FTP migration).
--   - auth_tokens rows are revoked, expired placeholders with no real JWTs/secrets and do not interfere with logins.
-- Idempotent: every statement skips rows that already exist by natural key.

-- 1. Chat rooms (3 rows)
insert into chat_rooms (room_code, purpose, created_at, updated_at)
select r.room_code, r.purpose, now(6), now(6)
from (
    select 'DEV-CHAT-MARKET-01' as room_code, 'MARKET' as purpose
    union all select 'DEV-CHAT-SUPPORT-01', 'SUPPORT'
    union all select 'DEV-CHAT-COMMUNITY-01', 'COMMUNITY'
) r
where not exists (select 1 from chat_rooms x where x.room_code = r.room_code);

-- 2. Chat participants (6 rows)
insert into chat_participants (room_id, user_id, role, created_at, updated_at)
select cr.id, u.id, cp.role, now(6), now(6)
from (
    select 'DEV-CHAT-MARKET-01' as room_code, 'minji.kim@example.com' as email, 'BUYER' as role
    union all select 'DEV-CHAT-MARKET-01', 'junho.park@example.com', 'SELLER'
    union all select 'DEV-CHAT-SUPPORT-01', 'seoyeon.lee@example.com', 'MEMBER'
    union all select 'DEV-CHAT-SUPPORT-01', 'admin@example.com', 'AGENT'
    union all select 'DEV-CHAT-COMMUNITY-01', 'doyoon.choi@example.com', 'MEMBER'
    union all select 'DEV-CHAT-COMMUNITY-01', 'haeun.jung@example.com', 'MEMBER'
) cp
join chat_rooms cr on cr.room_code = cp.room_code and cr.deleted_at is null
join users u on u.email = cp.email and u.deleted_at is null
where not exists (
    select 1 from chat_participants x where x.room_id = cr.id and x.user_id = u.id
);

-- 3. Chat messages (6 rows; types SYSTEM, TEXT, IMAGE)
insert into chat_messages (room_id, sender_id, type, content, attachment_url, external_message_id, read_at, created_at, updated_at)
select cr.id, u.id, m.type, m.content, m.attachment_url, m.ext_id, m.read_at, now(6), now(6)
from (
    select 'DEV-CHAT-MARKET-01' as room_code, null as email, 'SYSTEM' as type,
           '중고 거래 채팅방이 개설되었습니다.' as content, null as attachment_url,
           'dev-msg-001' as ext_id, timestamp '2026-11-20 10:00:00' as read_at
    union all select 'DEV-CHAT-MARKET-01', 'minji.kim@example.com', 'TEXT',
           '안녕하세요! 3단 논슬립 스텝 주말 직거래 가능할까요?', null,
           'dev-msg-002', timestamp '2026-11-20 10:02:00'
    union all select 'DEV-CHAT-MARKET-01', 'junho.park@example.com', 'TEXT',
           '네, 토요일 오후 2시에 분당역 근처에서 가능합니다.', null,
           'dev-msg-003', timestamp '2026-11-20 10:05:00'
    union all select 'DEV-CHAT-SUPPORT-01', 'seoyeon.lee@example.com', 'TEXT',
           '배송 중인 주문의 송장 확인 방법 문의드립니다.', null,
           'dev-msg-004', timestamp '2026-11-24 14:10:00'
    union all select 'DEV-CHAT-SUPPORT-01', 'admin@example.com', 'TEXT',
           '마이페이지 주문 내역에서 현재 배송 상태를 확인하실 수 있습니다.', null,
           'dev-msg-005', null
    union all select 'DEV-CHAT-COMMUNITY-01', 'doyoon.choi@example.com', 'IMAGE',
           '산책로 입구 안내 사진 공유합니다.', 'https://example.invalid/chat/walk-park-01.jpg',
           'dev-msg-006', null
) m
join chat_rooms cr on cr.room_code = m.room_code and cr.deleted_at is null
left join users u on u.email = m.email and u.deleted_at is null
where not exists (
    select 1 from chat_messages x where x.room_id = cr.id and x.external_message_id = m.ext_id
);

-- 4. Help tickets (4 rows; statuses OPEN, IN_PROGRESS, RESOLVED, CLOSED)
insert into help_tickets (requester_id, subject, content, status, created_at, updated_at)
select u.id, t.subject, t.content, t.status, now(6), now(6)
from (
    select 'minji.kim@example.com' as email, '[시드] 반려동물 품종 변경 방법 문의' as subject,
           '품종 미지정으로 등록한 반려동물의 품종을 나중에 수정할 수 있나요?' as content, 'RESOLVED' as status
    union all select 'junho.park@example.com', '[시드] 쿠폰 적용 최소 금액 기준 안내 요청',
           '장바구니 할인 후 금액 기준으로 쿠폰 최소 주문 금액이 계산되는지 궁금합니다.', 'IN_PROGRESS'
    union all select 'seoyeon.lee@example.com', '[시드] 배송 완료 상품 리뷰 작성 기간 문의',
           '배송 완료 후 며칠 이내에 리뷰를 작성할 수 있는지 확인 부탁드립니다.', 'CLOSED'
    union all select 'haeun.jung@example.com', '[시드] 알림 수신 설정 변경 위치 문의',
           '마이페이지에서 알림 수신 여부를 변경하는 메뉴 위치를 알고 싶습니다.', 'OPEN'
) t
join users u on u.email = t.email and u.deleted_at is null
where not exists (
    select 1 from help_tickets x where x.requester_id = u.id and x.subject = t.subject
);

-- 5. Help replies (3 rows)
insert into help_replies (ticket_id, author_id, content, created_at, updated_at)
select ht.id, u.id, r.content, now(6), now(6)
from (
    select '[시드] 반려동물 품종 변경 방법 문의' as subject, 'admin@example.com' as email,
           '마이페이지 > 내 반려동물 수정 화면에서 품종과 생년월일을 언제든 수정하실 수 있습니다.' as content
    union all select '[시드] 쿠폰 적용 최소 금액 기준 안내 요청', 'admin@example.com',
           '상품·카테고리 즉시할인 적용 후 결제 예정 금액을 기준으로 쿠폰 최소 주문 금액이 확인됩니다.'
    union all select '[시드] 배송 완료 상품 리뷰 작성 기간 문의', 'admin@example.com',
           '배송 완료 상태(DELIVERED)로 전환된 주문 항목은 주문 내역에서 리뷰 작성이 가능합니다.'
) r
join help_tickets ht on ht.subject = r.subject and ht.deleted_at is null
join users u on u.email = r.email and u.deleted_at is null
where not exists (
    select 1 from help_replies x where x.ticket_id = ht.id and x.author_id = u.id and x.content = r.content
);

-- 6. Notifications (5 rows)
insert into notifications (user_id, channel, type, title, message, link_url, read_flag, read_at, created_at, updated_at)
select u.id, n.channel, n.type, n.title, n.message, n.link_url, n.read_flag, n.read_at, now(6), now(6)
from (
    select 'minji.kim@example.com' as email, 'IN_APP' as channel, 'ORDER' as type,
           '[시드] 주문 배송이 완료되었습니다' as title,
           '예시 연어 동결건조 사료 외 1건의 배송이 완료되었습니다.' as message,
           '/mypage/orders' as link_url, 1 as read_flag, timestamp '2026-11-08 18:00:00' as read_at
    union all select 'minji.kim@example.com', 'IN_APP', 'RESERVATION',
           '[시드] 시니어 검진 예약이 확정되었습니다',
           '나비의 시니어 종합 건강검진 일정이 확정되었습니다.',
           '/mypage/reservations', 0, null
    union all select 'junho.park@example.com', 'IN_APP', 'BOARD_COMMENT',
           '[시드] 게시글에 새 댓글이 달렸습니다',
           '닥스훈트 허리 부담 줄이는 실내 환경 정리 글에 댓글이 등록되었습니다.',
           '/boards', 0, null
    union all select 'seoyeon.lee@example.com', 'IN_APP', 'ORDER',
           '[시드] 상품이 발송되었습니다',
           '주문하신 고양이 사료 및 스크래처 상품이 출고되었습니다.',
           '/mypage/orders', 0, null
    union all select 'doyoon.choi@example.com', 'IN_APP', 'INSURANCE',
           '[시드] 보장 가이드 참고 정보를 확인해 보세요',
           '반려동물 프로필 기준으로 참고할 보장 항목을 확인할 수 있습니다.',
           '/mypage', 1, timestamp '2026-11-25 09:00:00'
) n
join users u on u.email = n.email and u.deleted_at is null
where not exists (
    select 1 from notifications x where x.user_id = u.id and x.title = n.title
);

-- 7. Favorites (5 rows; polymorphic target_type + target_id referencing real seeded IDs)
insert into favorites (user_id, target_type, target_id, created_at, updated_at)
select u.id, 'VENDOR', v.id, now(6), now(6)
from (
    select 'minji.kim@example.com' as email, 'mapo-vet@example.com' as vendor_email
    union all select 'junho.park@example.com', 'bundang-vet@example.com'
    union all select 'seoyeon.lee@example.com', 'mapo-salon@example.com'
) fv
join users u on u.email = fv.email and u.deleted_at is null
join vendor v on v.email = fv.vendor_email and v.deleted_at is null
where not exists (
    select 1 from favorites x where x.user_id = u.id and x.target_type = 'VENDOR' and x.target_id = v.id
);

insert into favorites (user_id, target_type, target_id, created_at, updated_at)
select u.id, 'SHOP_PRODUCT', sp.id, now(6), now(6)
from (
    select 'minji.kim@example.com' as email, '예시 연어 동결건조 사료 1.5kg' as product_name
    union all select 'doyoon.choi@example.com', '예시 미끄럼방지 관절매트 4장'
) fp
join users u on u.email = fp.email and u.deleted_at is null
join shop_products sp on sp.name = fp.product_name and sp.deleted_at is null
where not exists (
    select 1 from favorites x where x.user_id = u.id and x.target_type = 'SHOP_PRODUCT' and x.target_id = sp.id
);

-- 8. Dashboard widgets (4 rows)
insert into dashboard_widgets (owner_id, widget_type, sort_order, config_json, created_at, updated_at)
select u.id, w.widget_type, w.sort_order, w.config_json, now(6), now(6)
from (
    select 'admin@example.com' as email, 'USER_GROWTH' as widget_type, 1 as sort_order, '{"rangeDays":30}' as config_json
    union all select 'admin@example.com', 'ORDER_SUMMARY', 2, '{"currency":"KRW"}'
    union all select 'admin@example.com', 'OPEN_HELP_TICKETS', 3, '{"limit":10}'
    union all select 'admin@example.com', 'INSURANCE_STALE_PRODUCTS', 4, '{"staleDays":180}'
) w
join users u on u.email = w.email and u.deleted_at is null
where not exists (
    select 1 from dashboard_widgets x where x.owner_id = u.id and x.widget_type = w.widget_type
);

-- 9. Admin action logs (4 rows; action_type enum CREATE/UPDATE/DELETE; references only R__01~R__05 tables)
insert into admin_action_logs (performed_by, action_type, target_table, target_id, description, created_at, updated_at)
select u.id, a.action_type, a.target_table, a.target_id, a.description, now(6), now(6)
from (
    select 'CREATE' as action_type, 'shop_products' as target_table,
           (select min(id) from shop_products where name = '예시 연어 동결건조 사료 1.5kg') as target_id,
           '[시드] 로컬 테스트용 상품 등록 검수' as description
    union all select 'UPDATE', 'vendor',
           (select min(id) from vendor where email = 'mapo-vet@example.com'),
           '[시드] 제휴 업체 승인 상태 확인'
    union all select 'CREATE', 'shop_coupons',
           (select min(id) from shop_coupons where code = 'DEV-WELCOME-3000'),
           '[시드] 로컬 테스트용 환영 쿠폰 생성'
    union all select 'UPDATE', 'help_tickets',
           (select min(id) from help_tickets where subject = '[시드] 반려동물 품종 변경 방법 문의'),
           '[시드] 고객 문의 답변 완료 처리'
) a
join users u on u.email = 'admin@example.com' and u.deleted_at is null
where a.target_id is not null
  and not exists (
      select 1 from admin_action_logs x
      where x.performed_by = u.id and x.target_table = a.target_table and x.description = a.description
  );

-- 10. Error reports (3 rows)
insert into error_reports (reporter_id, source, title, detail, related_url, stack_hash, created_at, updated_at)
select u.id, e.source, e.title, e.detail, e.related_url, e.stack_hash, now(6), now(6)
from (
    select 'minji.kim@example.com' as email, 'CUSTOMER_WEB' as source,
           '[시드] 느린 네트워크에서 이미지 재시도 로그' as title,
           '로컬 테스트 중 이미지 썸네일 로딩 지연 확인용 샘플 리포트입니다.' as detail,
           'https://example.invalid/boards/1' as related_url, 'seed-hash-001' as stack_hash
    union all select 'junho.park@example.com', 'API',
           '[시드] 잘못된 정렬 파라미터 400 응답 기록',
           '허용되지 않은 sortBy 입력 거부 동작 확인용 샘플 리포트입니다.',
           'https://example.invalid/api/boards', 'seed-hash-002'
    union all select null, 'BATCH',
           '[시드] 공시 확인일 180일 경과 상품 감지 알림',
           'DEMO-ALL-1 상품 확인일이 기준 기간을 경과했음을 기록한 샘플 리포트입니다.',
           'https://example.invalid/admin/insurance', 'seed-hash-003'
) e
left join users u on u.email = e.email and u.deleted_at is null
where not exists (select 1 from error_reports x where x.stack_hash = e.stack_hash);

-- 11. System logs (4 rows)
insert into logs (user_id, category, level, message, trace_id, client_ip, user_agent, created_at, updated_at)
select u.id, l.category, l.level, l.message, l.trace_id, l.client_ip, l.user_agent, now(6), now(6)
from (
    select 'minji.kim@example.com' as email, 'AUTH' as category, 'INFO' as level,
           '[시드] 로컬 테스트 계정 로그인 성공 기록' as message, 'seed-trace-001' as trace_id,
           '127.0.0.1' as client_ip, 'LocalSeedAgent/1.0' as user_agent
    union all select 'minji.kim@example.com', 'INSURANCE', 'INFO',
           '[시드] 보험 보장 가이드 규칙 엔진 v1 조회 완료', 'seed-trace-002',
           '127.0.0.1', 'LocalSeedAgent/1.0'
    union all select 'junho.park@example.com', 'SHOP', 'INFO',
           '[시드] 로컬 주문 생성 및 할인 계산 완료', 'seed-trace-003',
           '127.0.0.1', 'LocalSeedAgent/1.0'
    union all select null, 'SYSTEM', 'WARN',
           '[시드] 확인일 180일 초과 공시 상품 1건 감지', 'seed-trace-004',
           '127.0.0.1', 'LocalScheduler/1.0'
) l
left join users u on u.email = l.email and u.deleted_at is null
where not exists (select 1 from logs x where x.trace_id = l.trace_id);

-- 12. File uploads (4 rows; storage_provider = 'LOCAL:development' so MigrateLocalStorage.ps1 ignores them)
insert into file_uploads (
    storage_provider, storage_path, public_url, original_filename, content_type, size_bytes, checksum,
    target_type, target_id, created_at, updated_at
)
select 'LOCAL:development', f.storage_path, f.public_url, f.original_filename, f.content_type, f.size_bytes, f.checksum,
       f.target_type, f.target_id, now(6), now(6)
from (
    select 'seed/board/sample-board-01.jpg' as storage_path,
           'https://example.invalid/uploads/seed/board/sample-board-01.jpg' as public_url,
           'sample-board-01.jpg' as original_filename, 'image/jpeg' as content_type, 24576 as size_bytes,
           '0000000000000000000000000000000000000000000000000000000000000001' as checksum,
           'BOARD' as target_type, (select min(id) from boards where title = '[시드] 초코 첫 배냇미용 다녀온 후기') as target_id
    union all select 'seed/shop/sample-product-01.jpg',
           'https://example.invalid/uploads/seed/shop/sample-product-01.jpg',
           'sample-product-01.jpg', 'image/jpeg', 31200,
           '0000000000000000000000000000000000000000000000000000000000000002',
           'SHOP_PRODUCT', (select min(id) from shop_products where name = '예시 연어 동결건조 사료 1.5kg')
    union all select 'seed/market/sample-market-01.jpg',
           'https://example.invalid/uploads/seed/market/sample-market-01.jpg',
           'sample-market-01.jpg', 'image/jpeg', 19840,
           '0000000000000000000000000000000000000000000000000000000000000003',
           'MARKET_PRODUCT', (select min(id) from market_product where title = '[시드] 강아지 슬링백 이동가방 S사이즈')
    union all select 'seed/pet/sample-pet-01.jpg',
           'https://example.invalid/uploads/seed/pet/sample-pet-01.jpg',
           'sample-pet-01.jpg', 'image/jpeg', 27400,
           '0000000000000000000000000000000000000000000000000000000000000004',
           'PET', (select min(id) from pets where microchip_number = 'DEV-CHIP-0001')
) f
where not exists (
    select 1 from file_uploads x where x.storage_provider = 'LOCAL:development' and x.storage_path = f.storage_path
);

-- 13. Statistics (4 rows)
insert into statistics (metric, granularity, period_start, dimension_key, dimension_value, value, created_at, updated_at)
select s.metric, s.granularity, s.period_start, s.dimension_key, s.dimension_value, s.value, now(6), now(6)
from (
    select 'DAILY_ACTIVE_USERS' as metric, 'DAILY' as granularity, date '2026-11-26' as period_start, 'channel' as dimension_key, 'WEB' as dimension_value, 42.0 as value
    union all select 'DAILY_ACTIVE_USERS', 'DAILY', date '2026-11-27', 'channel', 'WEB', 48.0
    union all select 'INSURANCE_GUIDE_VIEWS', 'DAILY', date '2026-11-27', 'species', 'DOG', 19.0
    union all select 'SHOP_GROSS_SALES_KRW', 'MONTHLY', date '2026-11-01', 'currency', 'KRW', 159600.0
) s
where not exists (
    select 1 from statistics x
    where x.metric = s.metric and x.granularity = s.granularity and x.period_start = s.period_start
      and (x.dimension_key <=> s.dimension_key) and (x.dimension_value <=> s.dimension_value)
);

-- 14. OAuth accounts (3 rows; fictional provider IDs only)
insert into oauth_accounts (user_id, provider, provider_user_id, email_from_provider, avatar_url, refresh_token_hint, created_at, updated_at)
select u.id, o.provider, o.provider_user_id, u.email, null, 'dev-seed-disabled', now(6), now(6)
from (
    select 'junho.park@example.com' as email, 'google' as provider, 'dev-google-sub-0001' as provider_user_id
    union all select 'seoyeon.lee@example.com', 'kakao', 'dev-kakao-id-0002'
    union all select 'doyoon.choi@example.com', 'google', 'dev-google-sub-0003'
) o
join users u on u.email = o.email and u.deleted_at is null
where not exists (
    select 1 from oauth_accounts x where x.provider = o.provider and x.provider_user_id = o.provider_user_id
);

-- 15. Auth tokens (3 rows; revoked & expired placeholders; AuthService overwrites on real login)
insert into auth_tokens (
    user_id, provider, access_token, refresh_token, access_token_expiry, refresh_token_expiry,
    revoked, token_scope, created_at, updated_at
)
select u.id, t.provider, t.access_token, t.refresh_token,
       timestamp '2026-11-01 00:15:00', timestamp '2026-11-08 00:00:00',
       1, 'seed:revoked', now(6), now(6)
from (
    select 'junho.park@example.com' as email, 'LOCAL' as provider,
           'seed-revoked-access-001' as access_token, 'seed-revoked-refresh-001' as refresh_token
    union all select 'seoyeon.lee@example.com', 'LOCAL',
           'seed-revoked-access-002', 'seed-revoked-refresh-002'
    union all select 'doyoon.choi@example.com', 'LOCAL',
           'seed-revoked-access-003', 'seed-revoked-refresh-003'
) t
join users u on u.email = t.email and u.deleted_at is null
where not exists (
    select 1 from auth_tokens x where x.user_id = u.id and x.provider = t.provider
);
