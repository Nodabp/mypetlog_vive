-- V3: reference data the rule engine needs in every environment: coverage item catalog and rule set v1.
-- Product and breed data are NOT here: products come from admin registration, breed tags from the dev seed
-- (db/local-seed) or admin input.

insert into coverage_items (code, name, description, created_at, updated_at) values
 ('ACCIDENT',        '상해·사고 치료',   '사고나 상해로 인한 치료비', now(6), now(6)),
 ('HOSPITALIZATION', '입원비',           '질병·상해로 인한 입원 치료비', now(6), now(6)),
 ('OUTPATIENT',      '통원 진료',        '통원 진료비', now(6), now(6)),
 ('SURGERY',         '수술비',           '질병·상해로 인한 수술비', now(6), now(6)),
 ('PATELLA',         '슬개골 탈구',      '슬개골(무릎뼈) 탈구 치료·수술', now(6), now(6)),
 ('JOINT',           '관절 질환',        '고관절·관절염 등 관절 질환', now(6), now(6)),
 ('SKIN',            '피부 질환',        '피부염·알레르기성 피부 질환', now(6), now(6)),
 ('HEART',           '심장 질환',        '심장 질환 치료', now(6), now(6)),
 ('DENTAL',          '치과 치료',        '치주 질환 등 치과 치료', now(6), now(6)),
 ('EYE',             '안과 질환',        '백내장·각막 질환 등 안과 치료', now(6), now(6)),
 ('URINARY',         '비뇨기·신장 질환', '요로 결석·신장 질환 등', now(6), now(6)),
 ('RESPIRATORY',     '호흡기 질환',      '기관허탈·단두종 호흡기 질환 등', now(6), now(6));

insert into recommendation_rules (rule_version, rule_key, rule_value, description, active, created_at, updated_at) values
 ('v1', 'NEED.BASE.CODES',           'ACCIDENT,SURGERY,HOSPITALIZATION', '모든 반려동물에게 기본으로 검토하는 보장 항목', 1, now(6), now(6)),
 ('v1', 'NEED.BASE.IMPORTANCE',      'MEDIUM',                           '기본 보장 항목의 중요도', 1, now(6), now(6)),
 ('v1', 'NEED.PUPPY.MAX_MONTHS',     '12',                               '이 개월 수 이하이면 어린 개체 규칙 적용', 1, now(6), now(6)),
 ('v1', 'NEED.PUPPY.CODES',          'ACCIDENT',                         '어린 개체에게 추가로 중요한 보장 항목', 1, now(6), now(6)),
 ('v1', 'NEED.PUPPY.IMPORTANCE',     'HIGH',                             '어린 개체 보장 항목의 중요도', 1, now(6), now(6)),
 ('v1', 'NEED.SENIOR.MIN_YEARS.DOG', '7',                                '강아지 노령 기준 나이(만 나이)', 1, now(6), now(6)),
 ('v1', 'NEED.SENIOR.MIN_YEARS.CAT', '10',                               '고양이 노령 기준 나이(만 나이)', 1, now(6), now(6)),
 ('v1', 'NEED.SENIOR.CODES',         'HEART,JOINT,DENTAL,URINARY,EYE',   '노령 개체에게 추가로 중요한 보장 항목', 1, now(6), now(6)),
 ('v1', 'NEED.SENIOR.IMPORTANCE',    'MEDIUM',                           '노령 보장 항목의 중요도', 1, now(6), now(6)),
 ('v1', 'SCORE.W_COVERAGE',          '60',                               '필요 보장 충족도 가중치', 1, now(6), now(6)),
 ('v1', 'SCORE.W_RATE',              '20',                               '보장 비율 가중치', 1, now(6), now(6)),
 ('v1', 'SCORE.W_DEDUCTIBLE',        '10',                               '자기부담금 가중치(낮을수록 높은 점수)', 1, now(6), now(6)),
 ('v1', 'SCORE.W_WAITING',           '10',                               '대기 기간 가중치(짧을수록 높은 점수)', 1, now(6), now(6)),
 ('v1', 'SCORE.POINTS.HIGH',         '3',                                '중요도 HIGH 보장 항목의 충족도 배점', 1, now(6), now(6)),
 ('v1', 'SCORE.POINTS.MEDIUM',       '2',                                '중요도 MEDIUM 보장 항목의 충족도 배점', 1, now(6), now(6)),
 ('v1', 'SCORE.POINTS.LOW',          '1',                                '중요도 LOW 보장 항목의 충족도 배점', 1, now(6), now(6)),
 ('v1', 'SCORE.DEDUCTIBLE_CAP',      '100000',                           '이 금액 이상의 자기부담금은 자기부담 점수 0', 1, now(6), now(6)),
 ('v1', 'SCORE.WAITING_CAP_DAYS',    '90',                               '이 일수 이상의 대기 기간은 대기 점수 0', 1, now(6), now(6)),
 ('v1', 'SOURCE.STALE_DAYS',         '180',                              '출처 확인일이 이 일수를 넘으면 정보 갱신 필요로 표시', 1, now(6), now(6)),
 ('v1', 'RESULT.MAX_PRODUCTS',       '5',                                '응답에 포함하는 최대 상품 수', 1, now(6), now(6));
