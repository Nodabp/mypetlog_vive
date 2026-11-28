-- Local development reference data only. Never modifies existing rows or creates users.
INSERT INTO roles(code,name,created_at,updated_at)
SELECT 'USER','User',NOW(6),NOW(6) WHERE NOT EXISTS (SELECT 1 FROM roles WHERE code='USER');
INSERT INTO board_categories(id,name,description,created_at,updated_at)
SELECT 1,'자유','로컬 개발 기본 게시판',NOW(6),NOW(6) WHERE NOT EXISTS (SELECT 1 FROM board_categories WHERE id=1);
INSERT INTO pet_types(id,code,name,created_at,updated_at)
SELECT 1,'DOG','강아지',NOW(6),NOW(6) WHERE NOT EXISTS (SELECT 1 FROM pet_types WHERE id=1);
INSERT INTO pet_types(id,code,name,created_at,updated_at)
SELECT 2,'CAT','고양이',NOW(6),NOW(6) WHERE NOT EXISTS (SELECT 1 FROM pet_types WHERE id=2);
INSERT INTO pet_types(id,code,name,created_at,updated_at)
SELECT 3,'BIRD','조류',NOW(6),NOW(6) WHERE NOT EXISTS (SELECT 1 FROM pet_types WHERE id=3);
INSERT INTO pet_types(id,code,name,created_at,updated_at)
SELECT 4,'REPTILE','파충류',NOW(6),NOW(6) WHERE NOT EXISTS (SELECT 1 FROM pet_types WHERE id=4);
INSERT INTO pet_types(id,code,name,created_at,updated_at)
SELECT 5,'FISH','어류',NOW(6),NOW(6) WHERE NOT EXISTS (SELECT 1 FROM pet_types WHERE id=5);
INSERT INTO pet_types(id,code,name,created_at,updated_at)
SELECT 6,'OTHER','기타',NOW(6),NOW(6) WHERE NOT EXISTS (SELECT 1 FROM pet_types WHERE id=6);
