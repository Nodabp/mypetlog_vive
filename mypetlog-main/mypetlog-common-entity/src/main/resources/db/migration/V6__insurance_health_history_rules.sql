-- V6: rule set v2 = v1 + health-history rules (insurance guide stage 1).
-- The engine reads exactly one rule version (the newest active one), so v2 carries every v1 value plus the new
-- HISTORY.* keys; v1 is then deactivated. Re-runnable: every insert skips rows that already exist.
-- Keyword dictionary: HISTORY.CODES lists the coverage items that can be derived from a health record;
-- HISTORY.KEYWORDS.<code> lists the words searched in diagnosis/treatment text (matched on our server only, the text
-- itself is never sent to the external LLM). Only coverage item codes that exist in V3/V4 are mapped.

insert into recommendation_rules (rule_version, rule_key, rule_value, description, active, created_at, updated_at)
select 'v2', r.rule_key, r.rule_value, r.description, 1, now(6), now(6)
from recommendation_rules r
where r.rule_version = 'v1'
  and not exists (select 1 from recommendation_rules x where x.rule_version = 'v2' and x.rule_key = r.rule_key);

insert into recommendation_rules (rule_version, rule_key, rule_value, description, active, created_at, updated_at)
select 'v2', n.rule_key, n.rule_value, n.description, 1, now(6), now(6)
from (select 'HISTORY.LOOKBACK_MONTHS' as rule_key, '24' as rule_value, '진료 기록 반영 기간(개월). 이 기간 안의 진료만 사용' as description
      union all select 'HISTORY.RECENT_MONTHS', '12', '이 개월 수 안의 진료가 있으면 기왕증 일반 주의 안내 표시'
      union all select 'HISTORY.IMPORTANCE', 'HIGH', '진료 기록에서 도출된 보장 항목의 중요도'
      union all select 'HISTORY.CODES', 'PATELLA,DENTAL,SKIN,HEART,URINARY,SPINE,EYE', '진료 기록 키워드로 도출할 수 있는 보장 항목 코드'
      union all select 'HISTORY.KEYWORDS.PATELLA', '슬개골,탈구', '슬개골 탈구 관련 진료 키워드'
      union all select 'HISTORY.KEYWORDS.DENTAL', '치주,치석,발치,치은염', '치과 관련 진료 키워드'
      union all select 'HISTORY.KEYWORDS.SKIN', '피부염,아토피,농피증,알레르기', '피부 질환 관련 진료 키워드'
      union all select 'HISTORY.KEYWORDS.HEART', '심장,승모판,심비대', '심장 질환 관련 진료 키워드'
      union all select 'HISTORY.KEYWORDS.URINARY', '신장,요로,방광,결석', '비뇨기·신장 질환 관련 진료 키워드'
      union all select 'HISTORY.KEYWORDS.SPINE', '디스크,추간판', '척추·디스크 관련 진료 키워드'
      union all select 'HISTORY.KEYWORDS.EYE', '백내장,각막,결막염', '안과 질환 관련 진료 키워드') n
where not exists (select 1 from recommendation_rules x where x.rule_version = 'v2' and x.rule_key = n.rule_key);

-- Exactly one active version: the engine picks the newest active row, v1 is kept for history only.
update recommendation_rules set active = 0 where rule_version = 'v1';
