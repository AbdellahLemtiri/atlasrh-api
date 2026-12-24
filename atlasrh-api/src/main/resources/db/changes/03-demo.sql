--liquibase formatted sql

--changeset AyoubAmine:brf-8-demo context:@demo dbms:postgresql
--preconditions onFail:HALT
--precondition-sql-check expectedResult:3 SELECT count(*) FROM (VALUES ('${demoRhHash}'), ('${demoManagerHash}'), ('${demoEmployeeHash}')) AS hashes(value) WHERE value ~ '^\$2[aby]\$(1[0-9]|2[0-9]|3[01])\$[./A-Za-z0-9]{53}$'
INSERT INTO departments (name) VALUES ('AtlasRH Demo');

INSERT INTO employees (matricule, first_name, last_name, email, position, hire_date, department_id, role, password_hash)
SELECT 'DEMO-RH', 'Sara', 'Demo', 'rh@atlasrh.example', 'RH', CURRENT_DATE, id, 'RH', '${demoRhHash}'
FROM departments WHERE name = 'AtlasRH Demo';

INSERT INTO employees (matricule, first_name, last_name, email, position, hire_date, department_id, role, password_hash)
SELECT 'DEMO-MGR', 'Amine', 'Demo', 'manager@atlasrh.example', 'Manager', CURRENT_DATE, id, 'MANAGER', '${demoManagerHash}'
FROM departments WHERE name = 'AtlasRH Demo';

INSERT INTO employees (matricule, first_name, last_name, email, position, hire_date, department_id, manager_id, role, password_hash)
SELECT 'DEMO-EMP', 'Yasmine', 'Demo', 'employe@atlasrh.example', 'Développeuse', CURRENT_DATE, department_id, id, 'EMPLOYE', '${demoEmployeeHash}'
FROM employees WHERE matricule = 'DEMO-MGR';
