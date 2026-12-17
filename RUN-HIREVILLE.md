# Hireville · интеграция в репозиторий

Основа — main на коммите af7c3dd80. Это комплект изменений для существующего репозитория. Для отдельного запуска без сборки используйте Hireville-Ready.zip. Не копируйте сюда папку runtime от предыдущих запусков.

## Установка для Windows

1. В PowerShell из папки, где хотите создать новую копию, выполните git clone https://github.com/spceCat13/AI-Recruitment-Assistant.git Hireville-Integration, затем cd Hireville-Integration и git switch -c integration. Оригинальная папка с локальными правками останется без изменений.
2. Распакуйте содержимое архива изменений в корень клона с заменой одноимённых файлов. Рядом с README.md должны находиться build.bat, start.bat, backend, frontend, ai и db. Основная документация и docs сохраняются.
3. Проверьте java -version, javac -version, node -v, npm.cmd -v и python --version. Используйте JDK 21, Node.js 22.12+ или 24, Python 3.10+ и PostgreSQL 15–19 с pgcrypto. Нужны утилиты PostgreSQL, одного pgAdmin недостаточно. Пример нестандартного пути в PowerShell — $env:PG_BIN='D:\PostgreSQL\19\bin'.
4. Запустите build.bat. Скрипт переустанавливает зависимости из lock-файла в новой копии, собирает React, затем выполняет gradlew.bat bootJar. Нужен интернет или полный локальный кеш. Если уже взяли собранный JAR из Hireville-Ready.zip и оставили frontend/dist из этого комплекта, сборку можно пропустить. После изменения исходников пересоберите приложение.
5. Запустите start.bat и дождитесь OPEN. Откройте http://localhost:8080 и войдите как admin с паролем 1. На первой загрузке создаётся отдельная база данных. Не запускайте SQL в своей рабочей базе. Закрывайте приложение через stop.bat из этой же папки.
6. Дополнительно можно поставить FastAPI через setup.bat. Для настоящей модели установите Ollama и выполните SETUP-AI.cmd, затем START-AI.cmd вместо start.bat. Режим mock по умолчанию запускается без дополнительных библиотек.

## Внешняя ссылка на время защиты

1. Сначала убедитесь, что локальная страница открывается. Только один экземпляр программы должен занимать порты 8080, 8000 и 55483.
2. В PowerShell выполните winget install --id Cloudflare.cloudflared -e. Закройте терминал и откройте новый. Проверьте cloudflared --version. Если команда недоступна, на https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/downloads/ выберите Windows → Executable → 64-bit и положите файл с именем cloudflared.exe рядом с share.bat.
3. Запустите share.bat и скопируйте HTTPS-адрес с окончанием trycloudflare.com. Проверьте ссылку с телефона через мобильный интернет. Туннель открывает доступ к сайту, регистрации и файлам. Используйте вымышленные данные. Введённые пользователями изменения общего аккаунта видны другим посетителям.
4. Оставьте ноутбук включённым и не закрывайте оба окна. Для завершения нажмите Ctrl+C в окне туннеля, затем запустите stop.bat. После перезапуска туннеля адрес меняется.

## Что изменилось

| Путь | Назначение |
|---|---|
| frontend/src/App.tsx | Убраны подписи режима и рабочего пространства. Исправлены логин, сортировка разделов, выбор вакансии, её критерии, статус проверки и импорт HH. |
| frontend/src/api.ts | Относительный /api, сессия и CSRF, перевод admin в admin@hireville.test, повторный импорт и фактическое число откликов. |
| frontend/src/types.ts | Дополнительные состояния очереди. |
| frontend/vite.config.ts и .env.example | Настройка API, прокси Vite и отключение локальной имитации фронта. |
| Остальные файлы frontend | Версия интерфейса из предоставленного архива с зависимостями и сборкой. Заменяется полный фронт, поскольку в main другая версия. |
| backend/src/main/java/kz/turan/hireville/config/SecurityConfig.java | Публичная выдача страницы и статических ресурсов. Защита API сохраняется. |
| backend/src/main/resources/application.properties | Пароль из SPRING_DATASOURCE_PASSWORD, подключение к Python по HTTP на 8000. При запуске через start.py отдельный пароль задаётся автоматически. |
| ai/main.py | Переключение режима и сохранение точных цитат из резюме. |
| ai/mock_model.py и requirements.txt | Правила проверки навыков, стажа и имени, резервный HTTP-сервер и зависимости FastAPI. |
| db/schema.sql и fixtures.sql | Схема, справочники, учётная запись, три кандидата и вакансия. |
| samples | Образцы документов для загрузки. |
| start.py | Управление процессами, отдельным PostgreSQL и ролью hv_app. Настоящая отправка почты отключена при таком запуске. |
| .gitignore и frontend/.gitignore | Исключают временные файлы, локальные базы, пароли окружения, сборки и кеши. |

## Перед публикацией

Пароль БД уже присутствовал в публичной истории. Замените его для старой роли hireville_app через pgAdmin. В настройке запуска IntelliJ для отдельного запуска бэкенда задайте SPRING_DATASOURCE_PASSWORD с новым значением. Не добавляйте его в Git.

В корне клона выполните git rm -r --cached --ignore-unmatch frontend/node_modules ai/__pycache__ для удаления уже отслеживаемых кешей только из индекса. Затем git add . и git diff --cached --stat. Убедитесь, что в коммит не попали runtime, пароли, cloudflared.exe, локальные архивы и каталоги сборки. После проверки сделайте коммит в integration и откройте Pull Request.

## Полный список файлов пакета

Обозначение M указывает замену файла в main. Знак + указывает новый файл. Каталог frontend/dist включён для удобства, Git его игнорирует.

~~~text
M .gitignore
+ RUN-HIREVILLE.md
+ SETUP-AI.cmd
+ START-AI.cmd
M ai/main.py
+ ai/mock_model.py
+ ai/requirements.txt
M backend/src/main/java/kz/turan/hireville/config/SecurityConfig.java
M backend/src/main/resources/application.properties
+ build.bat
+ db/fixtures.sql
+ db/schema.sql
M frontend/.env.example
M frontend/.gitignore
+ frontend/.prettierrc
+ frontend/dist/assets/index-B_9AOe_6.css
+ frontend/dist/assets/index-PAfWk8_R.js
+ frontend/dist/index.html
M frontend/index.html
+ frontend/package-lock.json
M frontend/package.json
M frontend/src/App.tsx
M frontend/src/api.ts
M frontend/src/main.tsx
M frontend/src/styles.css
M frontend/src/types.ts
M frontend/tsconfig.app.json
M frontend/tsconfig.json
M frontend/tsconfig.node.json
M frontend/vite.config.ts
+ samples/applicant.docx
+ samples/applicant.pdf
+ setup.bat
+ share.bat
+ start.bat
+ start.py
+ stop.bat
~~~
