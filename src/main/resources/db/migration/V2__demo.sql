INSERT INTO programs (title, kind, hours, price) VALUES
('Разработка на Java', 'ADVANCED', 72, 18000),
('Анализ данных', 'RETRAINING', 320, 54000),
('Основы фотографии', 'GENERAL', 36, 9000);

INSERT INTO study_groups (code, program_id, start_date, end_date, capacity) VALUES
('ПК-01', 1, '2026-09-01', '2026-10-30', 12),
('ПП-01', 2, '2026-11-02', '2027-05-30', 20),
('ФО-01', 3, '2027-01-15', '2027-03-15', 10);

INSERT INTO students (full_name, birth_date, email) VALUES
('Орлова Анна Игоревна', '1999-02-15', 'orlova@example.org'),
('Соколов Лев Олегович', '1996-05-11', 'sokolov@example.org'),
('Крылова Мария Ильинична', '2001-08-03', 'krylova@example.org');

INSERT INTO enrollments (student_id, group_id, enrolled_on, status) VALUES
(1, 1, '2026-08-20', 'ACTIVE'), (2, 1, '2026-08-21', 'ACTIVE'),
(1, 2, '2026-10-25', 'PENDING'), (3, 3, '2026-12-20', 'PENDING');

INSERT INTO contracts (number, signed_on, enrollment_id, payer_name, amount)
SELECT 'Д-26-' || e.id, e.enrolled_on, e.id, s.full_name, p.price
FROM enrollments e JOIN students s ON s.id=e.student_id
JOIN study_groups g ON g.id=e.group_id JOIN programs p ON p.id=g.program_id;

INSERT INTO education_orders (number, issued_on, group_id, kind, posted) VALUES
('01-з', '2026-09-01', 1, 'ADMIT', true),
('02-в', '2026-10-30', 1, 'ISSUE', true),
('03-з', '2026-11-02', 2, 'ADMIT', false);

INSERT INTO order_items (order_id, enrollment_id, group_id) VALUES
(1,1,1), (1,2,1), (2,1,1), (2,2,1), (3,3,2);

INSERT INTO education_documents (order_item_id, kind, series, number, registration_number, issued_on)
VALUES (3, 'Удостоверение о повышении квалификации', 'ПК', '0001', 'ИДО-001', '2026-10-30'),
       (4, 'Удостоверение о повышении квалификации', 'ПК', '0002', 'ИДО-002', '2026-10-30');
