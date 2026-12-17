-- Only for an isolated presentation database.
begin;
create extension if not exists pgcrypto;
insert into users(name,email,password_hash) values ('Анна Ким','admin@hireville.test',crypt('1',gen_salt('bf',10)));
insert into vacancies(owner_id,name) select id,'Java-разработчик' from users where email='admin@hireville.test';
insert into vacancy_criteria(vacancy_id,position,text)
 select v.id, c.n, c.label from vacancies v cross join (values (0,'Java'),(1,'Spring Boot'),(2,'PostgreSQL')) c(n,label)
 where v.owner_id=(select id from users where email='admin@hireville.test') and v.name='Java-разработчик';
insert into resumes(owner_id,candidate_name,resume_text,source_id,status_id)
 select u.id,c.name,c.body,1,1 from users u cross join (values
 ('Анна Соколова','ФИО: Анна Соколова. Три года разрабатывала сервисы на Java. Создавала REST API на Spring Boot. Оптимизировала запросы в PostgreSQL.'),
 ('Данияр Юсупов','ФИО: Данияр Юсупов. Один год программировал на Java. Разрабатывал сервисы на Spring Boot. Использовал базу данных MySQL.'),
 ('Мария Волкова','ФИО: Мария Волкова. Работала аналитиком данных. Составляла отчёты на Python и писала SQL-запросы для SQLite.')
 ) c(name,body) where u.email='admin@hireville.test';
commit;
