# ТРК, заняття 3.3 — CI/CD: test, build, deploy, rollback

Дисципліна «Технології розгортання кросплатформених серверних додатків».
Проєкт за шаблоном викладача (`trk-deployment`): `client` (nginx) + `server` (Spring Boot) + `db` (MySQL).

## Що в папці

| Файл | Що це |
|---|---|
| `.gitlab-ci.yml` | **нове (3.3)**: етапи `test` → `build` → `deploy` (кнопка ▶) + `rollback` через `ROLLBACK_SHA` |
| `docker-compose.yml` | стек з 1.3 + ліміти ресурсів + **`healthcheck` для `client` (3.3)** |
| `client/Dockerfile`, `client/nginx.conf` | nginx з 1.3/2.3 (gzip, кеш статики, проксі `/api/`) |
| `server/Dockerfile`, `server/.dockerignore` | багатостадійна збірка з 1.2, `ARG/ENV APP_VERSION` → версія в `/health` |
| `.env.example` | зразок змінних (у конвеєрі замість `.env` — змінні GitLab) |
| `.gitignore` | `.env`, `*.pem` не потрапляють у git |

Прізвище в іменах контейнерів — `rudyk` (`rudyk-client`, `rudyk-server`, `rudyk-db`). Якщо папка стеку на VM
називається інакше — замініть `container_name` і `COMPOSE_PROJECT_NAME`.

**Перед першим push замініть у `.gitlab-ci.yml` `<тег-VM>` на тег вашого runner.**

## Перевірено локально
- тести сервера: `Tests run: 15, Failures: 0` (етап `test`);
- `docker compose config --quiet` — без помилок;
- кроки завдання `deploy` з тегом `abcd1234`: усі три контейнери `healthy`, `/health` →
  `{"status":"ok","version":"abcd1234","env":"production","database":"up","database_mode":"MySQL"}`, перевірка тега пройшла;
- поломка `gzip_levell 5;` → `container rudyk-client is unhealthy`, у логах
  `[emerg] unknown directive "gzip_levell"`; відкат на `abcd1234` → знову `healthy` і стара версія.

## Як перенести у ваш проєкт на gitlab.viti.edu.ua
Скопіюйте в корінь свого проєкту `.gitlab-ci.yml` і `docker-compose.yml` (або лише блок `healthcheck`
клієнта, якщо ваш compose уже відрізняється). Решта файлів у вас уже є з занять 1.2–2.3.

---


Позначки: `<прізвище>` → `rudyk` (як у назві папки стеку на VM), `<тег-VM>` — тег runner від викладача,
`<псевдонім>` — ваше SSH-ім'я VM. Усе робиться у **вашому** проєкті на `gitlab.viti.edu.ua` (гілка `main`).

## 0. Перевірки (2 хв)
На VM:
```bash
systemctl is-active gitlab-runner          # active
```
GitLab: **Settings → CI/CD → Runners** — runner з тегом `<тег-VM>`, зелений кружок.
GitLab: **Settings → Repository → Protected branches** — `main` захищена.

Локально (PowerShell, у папці проєкту):
```powershell
git check-ignore -v .env                   # має показати правило з .gitignore
git log --all --oneline -- .env            # має бути ПОРОЖНЬО
```

## 1. Частина B — test і build
1. `.gitlab-ci.yml` має лежати в корені проєкту (поряд із `docker-compose.yml`).
2. Замініть `<тег-VM>` на свій тег.
3. Закомітьте:
```powershell
git add .gitlab-ci.yml
git commit -m "CI: test, build, deploy, rollback"
git push
```
4. **Build → Pipelines**: `test` ✓ (`Tests run: 15, Failures: 0`), `build` ✓, `deploy` чекає ▶ (статус `Blocked` — нормально).
   **Deploy → Container Registry**: `server` і `client` з 8-символьним тегом.

> Файл одразу містить усі частини (B, D, E). Якщо викладач хоче бачити поетапні коміти — комітьте
> спершу лише `test`/`build`, потім додайте `.deploy`/`deploy`, потім `rollback`.

## 2. Частина C — 11 змінних
**Settings → CI/CD → Variables → Add variable**. Для КОЖНОЇ: Type `Variable`, Environments `production`,
**Protect variable** ✓.

| Key | Visibility |
|---|---|
| `DB_PASSWORD`, `DB_ROOT_PASSWORD`, `ADMIN_PASSWORD`, `JWT_SECRET` | **Masked** |
| `DB_NAME`, `DB_USERNAME`, `ADMIN_USERNAME`, `APP_ENV`, `WEB_PORT`, `API_PORT` | Visible |
| `COMPOSE_PROJECT_NAME` = `rudyk` (як папка стеку) | Visible |

Значення беріть з `.env` на VM по одному (без пробілів на краях):
```bash
cd ~/project/<прізвище>
grep '^DB_NAME=' .env
grep '^DB_PASSWORD=' .env | cut -d= -f2- | tr -d '\n' | wc -c   # довжина ≥ 8 для Masked
ls -la .env                                                      # -rw------- (інакше chmod 600 .env)
```
Не робіть скриншотів поля Value. Якщо пароль «засвітився» — змініть його (розділ 8 лекції).

## 3. Частина D — healthcheck для client і deploy
У `docker-compose.yml` у сервісі **client** між `restart: unless-stopped` і `ports:` вставте
(відступ — як у сусідніх ключів сервісу):
```yaml
    healthcheck:
      test: ["CMD", "wget", "-q", "-O", "/dev/null", "http://127.0.0.1/"]
      interval: 10s
      timeout: 3s
      retries: 5
      start_period: 5s
```
Перевірка й коміт:
```powershell
docker compose config --quiet     # нічого не виводить = ок
git diff --stat                   # 1 файл, 6 рядків додано, 0 видалено
git add docker-compose.yml
git commit -m "CI: healthcheck для client"
git push
```
У новому конвеєрі натисніть ▶ на `deploy`. Наприкінці журналу — контейнери `healthy` і JSON `/health`
з `version` = тег коміту.

Перевірка:
```bash
docker ps --format "table {{.Names}}\t{{.Image}}\t{{.Status}}" | grep <прізвище>   # на VM
docker volume ls | grep <прізвище>                                                # том БД на місці
```
```powershell
curl.exe --ssl-no-revoke -i https://<прізвище>.deploy.local:8443/api/health      # тунель ssh -N <псевдонім> відкритий
```
**Operate → Environments → production** — історія розгортань.

⚠️ Після переходу на конвеєр **не запускайте `docker compose up` на VM вручну**.

## 4. Частина E — зламати і відкотити
1. Запишіть робочий тег: **Operate → Environments → production** або `git rev-parse --short=8 HEAD`.
2. У `client/nginx.conf` одразу після `listen 80;` додайте `    gzip_levell 5;`
```powershell
git add client/nginx.conf
git commit -m "Свідома поломка nginx.conf"
git push
```
3. ▶ `deploy` → червоний на `--wait`: `container <прізвище>-client is unhealthy`; сайт дає `502`.
4. **Build → Pipelines → New pipeline**, гілка `main`, змінна `ROLLBACK_SHA` = тег з кроку 1 → **New pipeline**.
   Запуститься лише `rollback` → зелений, `/health` показує старий тег.
5. Виправлення коду:
```powershell
git log --oneline -3
git revert --no-edit HEAD
git push
```
   ▶ `deploy` у **найновішому** конвеєрі.

## 5. Фінальна перевірка
```powershell
git status --short
git ls-files | findstr /i "\.env"      # лише .env.example
```

## Що показати / ймовірні питання
- **Pipeline / stage / job / runner / executor**: запуск / крок (по черзі) / одиниця роботи (паралельно в етапі) /
  процес, що виконує завдання / спосіб запуску (`docker` — окремий тимчасовий контейнер).
- **Чому runner на VM?** Спільні runner'и не бачать ваш Docker; збірка через `/var/run/docker.sock`
  (Docker-outside-of-Docker) — образ одразу в демоні VM. Ціна: доступ ≈ root.
- **Навіщо `tags`?** Завдання бере лише runner з цим тегом — не потрапить на чужу VM.
- **Чому тег = хеш коміту?** Унікальний, не перезаписується (на відміну від `latest`), видно коміт, відкат = старий тег.
- **`CI_REGISTRY_*`** — попередньо визначені змінні; пароль — короткоживучий токен завдання.
- **`cache`** — `.m2/repository` між запусками (у журналі `maven-protected`).
- **Protected** — змінна лише на захищених гілках (на незахищеній — мовчки порожня).
  **Masked** — `[MASKED]` у журналі; це не шифрування. **Environment `production`** — бачать лише `deploy`/`rollback`
  (інакше `ADMIN_PASSWORD` потрапляє в `test` → 4 тести з 15 падають). Принцип найменших прав.
- **`when: manual`** — кнопка ▶, свідома точка контролю. **`resource_group`** — не два деплої одночасно.
  **`.deploy` + `extends`** — спільний шаблон. **`--wait`** + healthcheck — зелений = застосунок справді працює.
  **grep тега в `/health`** — працює саме та версія.
- **`rules` з `ROLLBACK_SHA`** — у відкатному конвеєрі є лише `rollback`; у звичайному його немає.
- **Що відкат не повертає**: дані БД (том `db-data`) і `docker-compose.yml` → тоді `git revert`.
  Зміни схеми — у два кроки.
- **`git revert` vs `git reset`** — revert додає зворотний коміт, історію не стирає.
- **Blue-green** — два середовища, миттєве перемикання трафіку; ціна — подвійні ресурси.
