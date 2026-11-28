-- V5: production reference data for roles and the full pet type list.
-- Breeds, SPINE coverage item and breed risk tags are already provided by V4__breed_risk_reference_data.sql
-- (merged from PR #3). This file only adds what V4 does not: the USER/ADMIN roles and the non-dog/cat pet types.
-- Idempotent: every statement skips rows that already exist by natural key.

-- 1. Core roles
insert into roles (code, name, description, created_at, updated_at)
select r.code, r.name, r.description, now(6), now(6)
from (select 'USER' as code, 'User' as name, '일반 회원 권한' as description
      union all select 'ADMIN', 'Admin', '관리자 권한') r
where not exists (select 1 from roles x where x.code = r.code);

-- 2. Pet types (DOG/CAT are also inserted by V4; re-running is safe)
insert into pet_types (code, name, created_at, updated_at)
select t.code, t.name, now(6), now(6)
from (select 'DOG' as code, '강아지' as name
      union all select 'CAT', '고양이'
      union all select 'BIRD', '조류'
      union all select 'REPTILE', '파충류'
      union all select 'FISH', '어류'
      union all select 'OTHER', '기타') t
where not exists (select 1 from pet_types x where x.code = t.code and x.deleted_at is null);
