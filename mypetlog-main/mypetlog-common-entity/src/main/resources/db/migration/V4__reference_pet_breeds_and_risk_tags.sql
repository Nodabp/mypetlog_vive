-- V4: production reference data for roles, pet types, SPINE coverage item, 22 breeds, and 65 verified breed risk tags.
-- Sources:
--   - roles / pet_types: application security & recommendation engine baseline codes
--   - pet_breeds (22) & breed_risk_tags (65): docs/INSURANCE_BREED_RISK_SOURCES_2026-11-28.md (checked 2026-11-28)
--   - 8 unverified ("근거 미확인") rows from the source document are intentionally excluded.
--   - pet_breeds.size_group is kept NULL because the source document does not define schema size_group codes.
-- Idempotent: every statement skips rows that already exist by natural key.

-- 1. Core roles
insert into roles (code, name, description, created_at, updated_at)
select r.code, r.name, r.description, now(6), now(6)
from (select 'USER' as code, 'User' as name, '일반 회원 권한' as description
      union all select 'ADMIN', 'Admin', '관리자 권한') r
where not exists (select 1 from roles x where x.code = r.code);

-- 2. Pet types
insert into pet_types (code, name, created_at, updated_at)
select t.code, t.name, now(6), now(6)
from (select 'DOG' as code, '강아지' as name
      union all select 'CAT', '고양이'
      union all select 'BIRD', '조류'
      union all select 'REPTILE', '파충류'
      union all select 'FISH', '어류'
      union all select 'OTHER', '기타') t
where not exists (select 1 from pet_types x where x.code = t.code and x.deleted_at is null);

-- 3. Additional coverage item for SPINE risk tags (verified no fixed 12-code enum in engine/API/front)
insert into coverage_items (code, name, description, created_at, updated_at)
select 'SPINE', '척추·디스크 질환', '추간판 질환(IVDD/IVDE)·퇴행성 척수병증 등 척추·디스크 질환', now(6), now(6)
where not exists (select 1 from coverage_items x where x.code = 'SPINE');

-- 4. Reference pet breeds (15 dog breeds + 7 cat breeds = 22 breeds; size_group = NULL)
insert into pet_breeds (type_id, name, size_group, created_at, updated_at)
select t.id, b.name, null, now(6), now(6)
from (select 'DOG' as type_code, '말티즈' as name
      union all select 'DOG', '푸들(토이·미니어처)'
      union all select 'DOG', '포메라니안'
      union all select 'DOG', '믹스견'
      union all select 'DOG', '비숑 프리제'
      union all select 'DOG', '시츄'
      union all select 'DOG', '치와와'
      union all select 'DOG', '요크셔 테리어'
      union all select 'DOG', '웰시 코기(펨브로크)'
      union all select 'DOG', '닥스훈트'
      union all select 'DOG', '프렌치 불독'
      union all select 'DOG', '시바 이누'
      union all select 'DOG', '골든 리트리버'
      union all select 'DOG', '래브라도 리트리버'
      union all select 'DOG', '코커 스패니얼'
      union all select 'CAT', '코리안 숏헤어(국내 단모 혼종묘)'
      union all select 'CAT', '러시안 블루'
      union all select 'CAT', '페르시안'
      union all select 'CAT', '브리티시 숏헤어'
      union all select 'CAT', '스코티시 폴드'
      union all select 'CAT', '랙돌'
      union all select 'CAT', '샴') b
join (select code, min(id) as id from pet_types where deleted_at is null group by code) t
  on t.code = b.type_code
where not exists (select 1 from pet_breeds x where x.type_id = t.id and x.name = b.name and x.deleted_at is null);

-- 5. Verified breed risk tags (46 dog + 19 cat = 65 rows; 8 unverified rows excluded)
insert into breed_risk_tags (breed_id, risk_tag, coverage_item_id, importance, source_note, source_url, created_at, updated_at)
select pb.id, r.risk_tag, ci.id, r.importance, r.source_note, r.source_url, now(6), now(6)
from (
      -- Dog breeds (15 breeds, 46 verified rows)
      select 'DOG' as type_code, '말티즈' as breed, 'PATELLA' as risk_tag, 'PATELLA' as coverage_code, 'HIGH' as importance,
             '국내 내측 슬개골 탈구 수술견 회고 연구에서 말티즈가 23% 이상으로 주요 비율을 차지' as source_note,
             'https://pubmed.ncbi.nlm.nih.gov/39250933/' as source_url
      union all select 'DOG', '말티즈', 'HEART', 'HEART', 'HIGH',
             '국내 소형견 퇴행성 승모판 질환 회고 연구 및 ACVIM 소형견 호발 기준에 말티즈 포함',
             'https://pubmed.ncbi.nlm.nih.gov/28057898/'
      union all select 'DOG', '말티즈', 'DENTAL', 'DENTAL', 'MEDIUM',
             '초소형견(<6.5kg)에서 치주질환 진단 위험이 대형견 대비 최대 5배 높음',
             'https://pubmed.ncbi.nlm.nih.gov/34293444/'

      union all select 'DOG', '푸들(토이·미니어처)', 'DENTAL', 'DENTAL', 'HIGH',
             '영국 1차 진료 역학에서 토이 푸들이 혼종 대비 치주질환 오즈비 3.97로 최고 위험',
             'https://pubmed.ncbi.nlm.nih.gov/34374104/'
      union all select 'DOG', '푸들(토이·미니어처)', 'PATELLA', 'PATELLA', 'HIGH',
             '소형·토이 견종에서 슬개골 탈구 진단 비율이 뚜렷하게 높으며 임상 주요 호발군에 포함',
             'https://pubmed.ncbi.nlm.nih.gov/27280025/'
      union all select 'DOG', '푸들(토이·미니어처)', 'HEART', 'HEART', 'MEDIUM',
             '영국 1차 진료 역학 및 ACVIM 가이드라인에서 소형 푸들이 퇴행성 승모판 질환 호발군으로 제시',
             'https://pubmed.ncbi.nlm.nih.gov/25807902/'
      union all select 'DOG', '푸들(토이·미니어처)', 'EYE', 'EYE', 'MEDIUM',
             '북미 원발성 품종 연관 백내장 역학에서 푸들 계열의 높은 백내장 유병률이 보고됨',
             'https://pubmed.ncbi.nlm.nih.gov/15762923/'
      union all select 'DOG', '푸들(토이·미니어처)', 'URINARY', 'URINARY', 'MEDIUM',
             '미국 1차 진료 역학에서 미니어처 푸들이 칼슘옥살레이트 요로결석 고위험 소형견으로 확인',
             'https://pubmed.ncbi.nlm.nih.gov/24834804/'

      union all select 'DOG', '포메라니안', 'PATELLA', 'PATELLA', 'HIGH',
             '영국 1차 진료 21만여 마리 역학에서 포메라니안의 슬개골 탈구 오즈비가 6.5로 최고 수준',
             'https://pubmed.ncbi.nlm.nih.gov/27280025/'
      union all select 'DOG', '포메라니안', 'DENTAL', 'DENTAL', 'HIGH',
             '미국 300만 건 진료 기록 분석에서 포메라니안 등 초소형견이 치주질환 최고위험군에 해당',
             'https://pubmed.ncbi.nlm.nih.gov/34293444/'
      union all select 'DOG', '포메라니안', 'HEART', 'HEART', 'MEDIUM',
             'ACVIM 합의 가이드라인에서 소형견의 연령 증가에 따른 점액종성 승모판 질환 호발 명시',
             'https://pubmed.ncbi.nlm.nih.gov/30974015/'

      union all select 'DOG', '믹스견', 'DENTAL', 'DENTAL', 'LOW',
             '순종 대비 일부 유전질환 위험은 낮으나 치주질환은 연령·체급에 따라 공통 발생',
             'https://pubmed.ncbi.nlm.nih.gov/32715500/'
      union all select 'DOG', '믹스견', 'PATELLA', 'PATELLA', 'LOW',
             '27,254건 비교 연구에서 순종 대비 다수 유전질환은 낮으나 일부 정형 질환은 유사 발생',
             'https://pubmed.ncbi.nlm.nih.gov/23683021/'

      union all select 'DOG', '비숑 프리제', 'URINARY', 'URINARY', 'HIGH',
             '미국 일반 동물병원 역학에서 비숑 프리제가 칼슘옥살레이트 요로결석 대표 고위험 품종으로 확인',
             'https://pubmed.ncbi.nlm.nih.gov/24834804/'
      union all select 'DOG', '비숑 프리제', 'SKIN', 'SKIN', 'HIGH',
             '3개 대륙 다기관 아토피성 피부염 연구에서 비숑 프리제의 품종 소인이 보고됨',
             'https://pubmed.ncbi.nlm.nih.gov/20187918/'
      union all select 'DOG', '비숑 프리제', 'EYE', 'EYE', 'MEDIUM',
             '북미 원발성 백내장 역학에서 비숑 프리제의 유전성·조기 백내장 발생 경향이 보고됨',
             'https://pubmed.ncbi.nlm.nih.gov/15762923/'

      union all select 'DOG', '시츄', 'EYE', 'EYE', 'HIGH',
             '영국 1차 진료 역학에서 시츄의 각막궤양 유병률이 3.45%(상위 3위)이며 건성각결막염 소인도 높음',
             'https://pubmed.ncbi.nlm.nih.gov/28630713/'
      union all select 'DOG', '시츄', 'BRACHY', 'RESPIRATORY', 'HIGH',
             '두개안면 단축(주둥이 비율 감소)에 따라 단두종 폐쇄성 기도 증후군(BOAS) 위험이 급증함',
             'https://pubmed.ncbi.nlm.nih.gov/26509577/'
      union all select 'DOG', '시츄', 'URINARY', 'URINARY', 'MEDIUM',
             '미국 1차 진료 역학에서 시츄가 칼슘옥살레이트 요로결석 고위험 소형견으로 확인됨',
             'https://pubmed.ncbi.nlm.nih.gov/24834804/'
      union all select 'DOG', '시츄', 'SKIN', 'SKIN', 'MEDIUM',
             '스위스·다기관 알레르기 피부염 연구에서 시츄의 아토피성 피부염 호발이 보고됨',
             'https://pubmed.ncbi.nlm.nih.gov/18485087/'
      union all select 'DOG', '시츄', 'DENTAL', 'DENTAL', 'MEDIUM',
             '소형·단두종 체형에서 치아 밀집으로 치주질환 위험이 높아짐',
             'https://pubmed.ncbi.nlm.nih.gov/34293444/'

      union all select 'DOG', '치와와', 'PATELLA', 'PATELLA', 'HIGH',
             '영국 1차 진료 역학에서 치와와의 슬개골 탈구 오즈비가 5.9로 상위 고위험군에 해당',
             'https://pubmed.ncbi.nlm.nih.gov/27280025/'
      union all select 'DOG', '치와와', 'DENTAL', 'DENTAL', 'HIGH',
             '영국 치와와 역학 및 미국 300만 건 분석에서 치주질환이 핵심 호발 질환으로 확인됨',
             'https://pubmed.ncbi.nlm.nih.gov/32046714/'
      union all select 'DOG', '치와와', 'HEART', 'HEART', 'HIGH',
             '영국 1차 진료 퇴행성 승모판 질환 및 치와와 질환 역학에서 심장 질환 호발이 확인됨',
             'https://pubmed.ncbi.nlm.nih.gov/25807902/'

      union all select 'DOG', '요크셔 테리어', 'PATELLA', 'PATELLA', 'HIGH',
             '영국 1차 진료 역학에서 요크셔 테리어의 슬개골 탈구 오즈비가 5.5로 고위험군에 해당',
             'https://pubmed.ncbi.nlm.nih.gov/27280025/'
      union all select 'DOG', '요크셔 테리어', 'DENTAL', 'DENTAL', 'HIGH',
             '미국 300만 건 진료 기록에서 요크셔 테리어가 치주질환 최고위험 소형견군으로 보고됨',
             'https://pubmed.ncbi.nlm.nih.gov/34293444/'
      union all select 'DOG', '요크셔 테리어', 'HEART', 'HEART', 'MEDIUM',
             '영국 1차 진료 역학에서 소형견군으로 퇴행성 승모판 질환 진단 위험이 높게 나타남',
             'https://pubmed.ncbi.nlm.nih.gov/25807902/'
      union all select 'DOG', '요크셔 테리어', 'URINARY', 'URINARY', 'MEDIUM',
             '미국 일반 동물병원 역학에서 요크셔 테리어가 칼슘옥살레이트 결석 호발 품종으로 보고됨',
             'https://pubmed.ncbi.nlm.nih.gov/24834804/'

      union all select 'DOG', '웰시 코기(펨브로크)', 'SPINE', 'SPINE', 'HIGH',
             '연골이영양 체형에 따른 추간판 탈출 위험과 SOD1 변이 연관 퇴행성 척수병증(DM) 소인이 확립됨',
             'https://pubmed.ncbi.nlm.nih.gov/19188595/'
      union all select 'DOG', '웰시 코기(펨브로크)', 'HIP', 'JOINT', 'MEDIUM',
             'OFA 품종별 고관절 방사선 통계에서 웰시 코기의 고관절 이형성증 선별 관리 대상 비중 확인',
             'https://ofa.org/diseases/disease-statistics/'

      union all select 'DOG', '닥스훈트', 'SPINE', 'SPINE', 'HIGH',
             '장체·단족 체형과 추간판 탈출증(IVDD/IVDE)의 강한 연관성이 다수 코호트 연구에서 입증됨',
             'https://pubmed.ncbi.nlm.nih.gov/27826450/'
      union all select 'DOG', '닥스훈트', 'DENTAL', 'DENTAL', 'MEDIUM',
             '소형 체급 특성상 치주질환 발생 위험이 대형견 대비 유의하게 높음',
             'https://pubmed.ncbi.nlm.nih.gov/34293444/'

      union all select 'DOG', '프렌치 불독', 'BRACHY', 'RESPIRATORY', 'HIGH',
             '영국 1차 진료 비교 연구에서 BOAS 오즈비 30.89, 협착 비공 오즈비 42.14로 극고위험',
             'https://pubmed.ncbi.nlm.nih.gov/34911586/'
      union all select 'DOG', '프렌치 불독', 'SKIN', 'SKIN', 'HIGH',
             '영국 비교 연구 및 다기관 아토피 연구에서 피부주름염·피부감염·아토피 소인이 매우 높음',
             'https://pubmed.ncbi.nlm.nih.gov/34911586/'
      union all select 'DOG', '프렌치 불독', 'SPINE', 'SPINE', 'HIGH',
             '연골이영양 및 단두 체형에 따른 흉요추 추간판 탈출·척추 기형 위험이 높음',
             'https://pubmed.ncbi.nlm.nih.gov/23894377/'
      union all select 'DOG', '프렌치 불독', 'EYE', 'EYE', 'HIGH',
             '단두종 전체의 각막궤양 오즈비가 혼종 대비 11.18로 안표면 손상 위험이 큼',
             'https://pubmed.ncbi.nlm.nih.gov/28630713/'

      union all select 'DOG', '시바 이누', 'SKIN', 'SKIN', 'HIGH',
             '시바 이누는 아토피성 피부염 호발 품종으로 피부 장벽·미생물군 이상 연구가 다수 보고됨',
             'https://pubmed.ncbi.nlm.nih.gov/37864204/'
      union all select 'DOG', '시바 이누', 'EYE', 'EYE', 'HIGH',
             '전방각 협소 및 빗살인대 이형성 관련 원발성 폐쇄각 녹내장 유전 소인이 강하게 보고됨',
             'https://pubmed.ncbi.nlm.nih.gov/16497230/'

      union all select 'DOG', '골든 리트리버', 'HIP', 'JOINT', 'HIGH',
             '미국 대규모 수의 데이터베이스(1964–2003) 및 OFA 통계에서 고관절 이형성증 대표 호발 견종',
             'https://pubmed.ncbi.nlm.nih.gov/18598150/'
      union all select 'DOG', '골든 리트리버', 'SKIN', 'SKIN', 'HIGH',
             '영국 90만 마리 역학에서 외이염 오즈비 2.23이며 다기관 아토피성 피부염 호발 견종으로 확인',
             'https://pubmed.ncbi.nlm.nih.gov/34488894/'
      union all select 'DOG', '골든 리트리버', 'HEART', 'HEART', 'MEDIUM',
             '가족성 대동맥판하협착증(SAS)의 유전 경향과 심초음파 소견이 골든 리트리버에서 보고됨',
             'https://pubmed.ncbi.nlm.nih.gov/22417094/'

      union all select 'DOG', '래브라도 리트리버', 'HIP', 'JOINT', 'HIGH',
             '대규모 역학 및 OFA 품종 통계에서 고관절 이형성증 주요 호발 대형견으로 확인됨',
             'https://pubmed.ncbi.nlm.nih.gov/18598150/'
      union all select 'DOG', '래브라도 리트리버', 'SKIN', 'SKIN', 'HIGH',
             '영국 1차 진료 외이염 전체 사례의 9.44%를 차지하며 아토피성 피부염 호발군에 포함',
             'https://pubmed.ncbi.nlm.nih.gov/34488894/'

      union all select 'DOG', '코커 스패니얼', 'SKIN', 'SKIN', 'HIGH',
             '영국 잉글리시 코커 스패니얼 2024 역학에서 외이염이 대표적 고위험 질환으로 확인됨',
             'https://pubmed.ncbi.nlm.nih.gov/38233914/'
      union all select 'DOG', '코커 스패니얼', 'EYE', 'EYE', 'HIGH',
             '건성각결막염(KCS) 및 스패니얼 계열 각막궤양(OR 3.13)·백내장 호발이 확인됨',
             'https://pubmed.ncbi.nlm.nih.gov/34131932/'
      union all select 'DOG', '코커 스패니얼', 'DENTAL', 'DENTAL', 'MEDIUM',
             '영국 잉글리시 코커 스패니얼 1차 진료 역학에서 치주질환이 주요 빈발 질환으로 보고됨',
             'https://pubmed.ncbi.nlm.nih.gov/38233914/'

      -- Cat breeds (7 breeds, 19 verified rows)
      union all select 'CAT', '코리안 숏헤어(국내 단모 혼종묘)', 'DENTAL', 'DENTAL', 'MEDIUM',
             '영국 1차 진료 고양이 역학에서 혼종 단모묘 포함 전체 고양이 치주질환 연간 유병률 15.2%',
             'https://pubmed.ncbi.nlm.nih.gov/36912667/'
      union all select 'CAT', '코리안 숏헤어(국내 단모 혼종묘)', 'URINARY', 'URINARY', 'MEDIUM',
             '실내 사육·중성화·과체중 고양이 전반에서 하부요로질환(FLUTD) 발생 위험이 높음',
             'https://pubmed.ncbi.nlm.nih.gov/11345305/'
      union all select 'CAT', '코리안 숏헤어(국내 단모 혼종묘)', 'KIDNEY', 'URINARY', 'MEDIUM',
             'ISFM 가이드라인 및 1차 진료 역학에서 고양이 전반(특히 중·노령) 만성신장질환 비중이 높음',
             'https://pubmed.ncbi.nlm.nih.gov/26936494/'

      union all select 'CAT', '러시안 블루', 'EYE', 'EYE', 'LOW',
             '러시안 블루에서 상염색체 열성 경향의 조기 양측성 유전성 백내장이 보고됨',
             'https://pubmed.ncbi.nlm.nih.gov/29364031/'
      union all select 'CAT', '러시안 블루', 'URINARY', 'URINARY', 'LOW',
             '러시안 블루 일부 개체에서 FAM8A1 변이 연관 배뇨저류·신경증후군이 보고됨(희귀 변이)',
             'https://pubmed.ncbi.nlm.nih.gov/40266280/'

      union all select 'CAT', '페르시안', 'KIDNEY', 'URINARY', 'HIGH',
             '영국 페르시안 역학에서 신장질환이 전체 사망 원인 1위(23.4%)이며 PKD1 유전 변이 호발',
             'https://pubmed.ncbi.nlm.nih.gov/31530836/'
      union all select 'CAT', '페르시안', 'EYE', 'EYE', 'HIGH',
             '영국 페르시안 3,235마리 역학에서 안과 질환 15.3%(안구 분비물 5.8%)로 매우 빈발',
             'https://pubmed.ncbi.nlm.nih.gov/31530836/'
      union all select 'CAT', '페르시안', 'BRACHY', 'RESPIRATORY', 'HIGH',
             '극단적 단두 안면 구조로 상부 기도 협착·호흡 부담 및 피부·안과 합병증 위험이 큼',
             'https://pubmed.ncbi.nlm.nih.gov/31530836/'
      union all select 'CAT', '페르시안', 'DENTAL', 'DENTAL', 'MEDIUM',
             '단축된 턱 구조와 치아 밀집으로 영국 페르시안 역학에서 치과 질환이 11.3% 기록됨',
             'https://pubmed.ncbi.nlm.nih.gov/31530836/'
      union all select 'CAT', '페르시안', 'URINARY', 'URINARY', 'MEDIUM',
             '영국 의뢰병원 역학에서 페르시안의 상부 요로결석·요관폐색 위험이 혼종묘 대비 유의하게 높음',
             'https://pubmed.ncbi.nlm.nih.gov/36860138/'

      union all select 'CAT', '브리티시 숏헤어', 'HEART', 'HEART', 'HIGH',
             'ACVIM 고양이 심근병증 합의 가이드라인에서 비대성 심근병증(HCM) 유전 소인 품종으로 명시',
             'https://pubmed.ncbi.nlm.nih.gov/32246865/'
      union all select 'CAT', '브리티시 숏헤어', 'KIDNEY', 'URINARY', 'MEDIUM',
             'UC Davis 유전검사실 안내에서 페르시안 연관 계통으로 PKD1 변이 선별 대상 품종에 포함',
             'https://vgl.ucdavis.edu/test/pkd1-cat'
      union all select 'CAT', '브리티시 숏헤어', 'URINARY', 'URINARY', 'MEDIUM',
             '영국 의뢰병원 역학에서 브리티시 숏헤어의 상부 요로결석·요관폐색 위험이 혼종묘 대비 높음',
             'https://pubmed.ncbi.nlm.nih.gov/36860138/'

      union all select 'CAT', '스코티시 폴드', 'KIDNEY', 'URINARY', 'MEDIUM',
             '일본 다품종 PKD1 유전자 조사에서 스코티시 폴드의 PKD1 변이 보유율이 높게 보고됨',
             'https://pubmed.ncbi.nlm.nih.gov/31155548/'

      union all select 'CAT', '랙돌', 'HEART', 'HEART', 'HIGH',
             'MYBPC3 R820W 변이 연관 가족성 비대성 심근병증(HCM)과 심장사 위험이 입증됨',
             'https://pubmed.ncbi.nlm.nih.gov/24525044/'
      union all select 'CAT', '랙돌', 'KIDNEY', 'URINARY', 'MEDIUM',
             '랙돌에서 만성신장질환 및 옥살레이트 유사 신증 발생 경향이 임상 문헌에 보고됨',
             'https://pubmed.ncbi.nlm.nih.gov/19095478/'
      union all select 'CAT', '랙돌', 'URINARY', 'URINARY', 'MEDIUM',
             '고양이 칼슘옥살레이트 결석 및 하부요로질환 고위험군으로 임상 관리 대상에 포함됨',
             'https://pubmed.ncbi.nlm.nih.gov/11345305/'

      union all select 'CAT', '샴', 'DENTAL', 'DENTAL', 'HIGH',
             '영국 18,249마리 역학에서 샴 고양이의 치주질환 유병률이 18.7%로 개별 품종 최상위권',
             'https://pubmed.ncbi.nlm.nih.gov/36912667/'
      union all select 'CAT', '샴', 'URINARY', 'URINARY', 'MEDIUM',
             '고양이 하부요로질환(FLUTD) 역학 및 1차 진료 통계에서 순종묘 주요 관리 질환으로 보고됨',
             'https://pubmed.ncbi.nlm.nih.gov/25178688/'
     ) r
join (select code, min(id) as id from pet_types where deleted_at is null group by code) pt
  on pt.code = r.type_code
join (select type_id, name, min(id) as id from pet_breeds where deleted_at is null group by type_id, name) pb
  on pb.type_id = pt.id and pb.name = r.breed
join coverage_items ci
  on ci.code = r.coverage_code and ci.deleted_at is null
where not exists (
    select 1 from breed_risk_tags x
    where x.breed_id = pb.id
      and x.risk_tag = r.risk_tag
      and x.coverage_item_id = ci.id
);
