# ❤️ Pulsia

App web personal para seguir tu semana de salud: **dieta, medicación, estudios médicos y turnos**, de lunes a domingo, más un **registro de presión arterial y glucosa** con historial y gráfico, con **recordatorios por Telegram** que traen un botón "✅ Hecho". También podés **anotar mediciones respondiéndole al bot** (`120/80`, `95 ayunas`), fijar **objetivos propios** que te indicó tu médico, ver la **adherencia a la medicación** y sacar un **informe para el médico** (PDF o planilla).

Se puede **instalar en el celular** como una app (PWA) y tiene tema claro, oscuro o automático.

Varias personas comparten la misma instancia y cada una ve **solo su propia información**.

📘 **Guía para usuarios:** [docs/guia-usuario/Pulsia-Guia-de-uso.pdf](docs/guia-usuario/Pulsia-Guia-de-uso.pdf) explica, sin tecnicismos, cómo crear la cuenta, conectar a Pulsito en Telegram y registrar todo. Pasásela a quien vaya a usar la app.

| | |
|---|---|
| **Backend** | Java 17 · Spring Boot 3.4 · Spring Data JPA · Spring Security + JWT · PostgreSQL · Flyway · springdoc (Swagger) |
| **Frontend** | React 19 · TypeScript · Vite · mobile-first (navegación inferior, formularios tipo *bottom sheet*, modo oscuro automático) |
| **Tests** | JUnit 5 · Mockito · MockMvc · Testcontainers (Postgres real) · Vitest (frontend) |
| **Infra** | Docker · docker-compose · GitHub Actions |
| **Notificaciones** | Telegram Bot API (gratis), con scheduler propio (`@Scheduled` cada minuto) |

---

## Índice

1. [Correr el proyecto localmente](#1-correr-el-proyecto-localmente)
2. [Crear el bot de Telegram](#2-crear-el-bot-de-telegram-2-minutos-gratis)
3. [Cómo funcionan los recordatorios](#3-cómo-funcionan-los-recordatorios)
4. [API](#4-api)
5. [Tests y CI](#5-tests-y-ci)
6. [Desplegar en Render + Supabase](#6-desplegar-en-render--supabase)
7. [Variables de entorno](#7-variables-de-entorno)
8. [Modelo de datos y decisiones](#8-modelo-de-datos-y-decisiones)
9. [Cuenta y seguridad](#9-cuenta-y-seguridad)
10. [Backups](#10-backups)
11. [Instalar en el celular](#11-instalar-en-el-celular)

---

## 1. Correr el proyecto localmente

### Opción A: todo con Docker (un solo comando)

Requisito: [Docker Desktop](https://www.docker.com/products/docker-desktop/).

```bash
cp .env.example .env        # opcional: completá TELEGRAM_BOT_TOKEN para tener recordatorios
docker compose up --build
```

| Servicio | URL |
|---|---|
| App (frontend) | http://localhost:3000 |
| API | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html (solo en dev; con `APP_ENV=prod` está apagado) |
| Postgres | `localhost:5432`, base `salud`, usuario/clave `salud` |
| Backups | carpeta `./backups`, uno por día ([sección 10](#10-backups)) |

Para que otra persona de tu misma red Wi-Fi la use, tiene que entrar a `http://<IP-de-tu-PC>:3000`. Puede que tengas que habilitar el puerto 3000 en el firewall.

Para frenar: `docker compose down` (agregá `-v` para borrar también los datos).

**Cuenta demo con datos:** con la app levantada, `python scripts/seed_demo.py` crea una cuenta ficticia con un mes de medicación (con tomas marcadas y algunos olvidos), dieta, turnos, estudios, presión, glucosa y objetivos, más agenda para las dos semanas siguientes. El email y la contraseña están al principio del script. Si la volvés a correr, borra esa cuenta y la recrea con fechas alrededor de hoy; no toca ninguna otra.

### Opción B: desarrollo con recarga en caliente

Requisitos: Java 17+, Node 20.19+ y Docker (solo para Postgres).

```bash
# 1) Base de datos
docker compose up -d db

# 2) Backend (http://localhost:8080). No hace falta tener Maven instalado: se usa el wrapper.
cd backend
./mvnw spring-boot:run            # en Windows: mvnw.cmd spring-boot:run

# 3) Frontend (http://localhost:5173), en otra terminal
cd frontend
npm install
npm run dev
```

Vite redirige `/api` a `localhost:8080`, así que no hay problemas de CORS. Para probar desde el celular en la misma red Wi-Fi, abrí `http://<IP-de-tu-PC>:5173`.

Para pasarle variables al backend en desarrollo (por ejemplo el token del bot):

```bash
# Linux / macOS / Git Bash
TELEGRAM_BOT_TOKEN=123:ABC TELEGRAM_BOT_USERNAME=PulsitoAppBot ./mvnw spring-boot:run
```
```powershell
# PowerShell
$env:TELEGRAM_BOT_TOKEN="123:ABC"; $env:TELEGRAM_BOT_USERNAME="PulsitoAppBot"; .\mvnw.cmd spring-boot:run
```

---

## 2. Crear el bot de Telegram (2 minutos, gratis)

1. En Telegram, buscá **[@BotFather](https://t.me/BotFather)** (tiene tilde azul de verificado) y tocá **Iniciar**.
2. Enviale `/newbot`.
3. Como **nombre visible** poné `Pulsito`: es el asistente de Pulsia y así se presenta en los mensajes.
4. Elegí un **username** que termine en `bot`, por ejemplo `PulsitoAppBot`. Si está tomado, probá otra variante (`PulsitoSaludBot`, `PulsiaPulsitoBot`…).
5. BotFather te responde con el **token**, que tiene esta forma: `7412345678:AAH...xyz`.
6. Ponelo en tu `.env` (o en las variables de entorno de Render):

   ```env
   TELEGRAM_BOT_TOKEN=7412345678:AAH...xyz
   TELEGRAM_BOT_USERNAME=PulsitoAppBot
   ```

7. Reiniciá el backend. En el log vas a ver `Telegram en modo polling` (local) o `Webhook de Telegram registrado en ...` (producción).

> **¿Ya tenés un bot creado con otro nombre?** Mandale `/setname` a BotFather para que se llame `Pulsito`; el token sigue igual. El *username* (`@...Bot`) no se cambia desde BotFather: si también querés cambiarlo, creá un bot nuevo con `/newbot` y reemplazá el token y el username en el `.env`.

> ⚠️ El token da control total sobre el bot. **No lo subas al repo**: `.env` ya está en `.gitignore`. Si se filtra, revocalo con `/revoke` en BotFather.

Opcional, también en BotFather: `/setdescription`, `/setuserpic` y `/setcommands` con:

```
start - Obtener mi código de vinculación
ayuda - Cómo anotar presión y glucosa
```

### Vincular tu cuenta (cada persona hace esto una vez)

1. En la app, entrá a la pestaña **🔔 Telegram** y tocá **Abrir @TuBot**.
2. En Telegram tocá **Iniciar** (o escribí `/start`).
3. El bot te responde con un código de 6 caracteres, por ejemplo `K7P2QX`, que vence en 15 minutos.
4. Pegalo en la app y tocá **Vincular**. El bot te confirma con "✅ ¡Listo!".

Cada chat de Telegram queda asociado a una sola cuenta. Si lo vinculás a otra, se mueve a la última.

### Anotar mediciones desde Telegram

Una vez vinculado, escribile al bot y la medición queda guardada con la hora del mensaje:

| Mensaje | Qué guarda |
|---|---|
| `120/80` | Presión 120/80 mmHg |
| `95 ayunas` | Glucosa 95 mg/dL en ayunas (también `antes`, `después`/`post`, `dormir`) |
| `140` | Glucosa sin momento indicado |
| `/ayuda` | Los ejemplos |

El bot confirma con "✅ Registré tu presión: 120/80 mmHg (hoy 07:00)" o explica por qué no la guardó (por ejemplo, si la sistólica no es mayor que la diastólica).

### Polling y webhook

| Modo | Cuándo usarlo | Cómo funciona |
|---|---|---|
| `polling` (por defecto) | Desarrollo local | El backend le pregunta a Telegram por mensajes nuevos (`getUpdates`). **No necesita URL pública.** |
| `webhook` | Producción | Al arrancar, el backend registra `TELEGRAM_WEBHOOK_URL/api/telegram/webhook` con `setWebhook`, y Telegram le hace POST con cada mensaje. Se valida el header `X-Telegram-Bot-Api-Secret-Token`. |
| `disabled` | Tests o sin bot | No se conecta a Telegram. |

---

## 3. Cómo funcionan los recordatorios

`ReminderScheduler` corre **cada minuto** (`REMINDERS_CRON`) y llama a `ReminderService.processDueReminders(ahora)`:

| Tipo | Cuándo se envía | Ejemplo |
|---|---|---|
| 💊 Medicación | A la hora exacta de cada toma, si todavía no se marcó como tomada | `💊 Es hora de tomar Siderblut, 1 comprimido (08:00)` |
| 🩺 Turno | `REMINDERS_LEAD_MINUTES` antes (60 por defecto) | `🩺 Turno con Dra. Pérez (Cardiología) hoy a las 10:00` + `📍 Av. Belgrano 123` |
| 🧪 Estudio | `REMINDERS_LEAD_MINUTES` antes | `🧪 Estudio: Análisis de sangre hoy a las 10:30` + `📝 En ayunas` |
| 🩺 Presión · 🩸 Glucosa | A la hora que elijas en **Cuenta**, solo si ese día todavía no anotaste una medición | `🩺 Es hora de tomarte la presión.` + `Respondeme con los valores y la registro, por ejemplo: 120/80` |

- Los avisos de medicación, turnos y estudios traen un botón inline **✅ Hecho** (los de signos vitales no: se responden con los valores). Al tocarlo, Telegram manda un `callback_query` al backend, que marca la toma como tomada (o el turno/estudio como realizado), responde "¡Registrado! ✅" y edita el mensaje. El backend verifica que el ítem pertenezca al usuario de ese chat.
- **Sin duplicados:** cada envío queda en `notification_logs` con la clave única `(tipo, referencia, fecha_hora)`. Si ya figura como enviado, no se repite.
- **Reintentos:** si Telegram falla, se guarda el error y se reintenta el minuto siguiente (máximo 5 intentos).
- **Tolerancia a caídas:** si el servidor estuvo dormido, igual se envían los recordatorios con hasta `REMINDERS_GRACE_MINUTES` (15) de atraso. Más tarde que eso se descartan, para no avisar "es hora de tomar..." tres horas después.
- Si cargás un turno a menos de una hora de que empiece, el aviso sale en el minuto siguiente.
- Todas las horas se interpretan en `APP_TIMEZONE` (por defecto `America/Argentina/Buenos_Aires`). El frontend consulta `GET /api/time` al abrir y usa esa misma hora para "hoy" y "ahora", así un celular con otra zona horaria o con el reloj corrido no carga mediciones en el día equivocado.

---

## 4. API

Documentación interactiva en **`/swagger-ui.html`**, solo en desarrollo: con `APP_ENV=prod` Swagger y `/v3/api-docs` devuelven 404. Para usarla: hacé login en `POST /api/auth/login`, copiá el `token` y pegalo en **Authorize**.

| Método | Endpoint | Descripción |
|---|---|---|
| POST | `/api/auth/register` | Crear cuenta → `{ token, user }` |
| POST | `/api/auth/login` | Login → `{ token, user }` |
| GET | `/api/auth/me` | Usuario actual (incluye `settings`: horarios de aviso y objetivos) |
| POST | `/api/auth/password-reset/request` | `{ email }` → manda un código de 6 dígitos por Telegram (202 siempre, exista o no la cuenta) |
| POST | `/api/auth/password-reset/confirm` | `{ email, code, newPassword }` |
| PUT | `/api/account/profile` | `{ name }` |
| PUT | `/api/account/settings` | `{ bpReminderTime, glucoseReminderTime, targetSystolic, targetDiastolic, targetGlucoseFasting, targetGlucoseAfterMeal }` (todos opcionales) |
| PUT | `/api/account/password` | `{ currentPassword, newPassword }` → nuevo token; cierra las demás sesiones |
| POST | `/api/account/delete` | `{ password }` → borra la cuenta y todos sus datos |
| GET | `/api/time` | Hora actual del servidor en `APP_TIMEZONE` (público) |
| GET | `/api/week?date=YYYY-MM-DD` | Semana (lunes a domingo) que contiene la fecha, con los 4 tipos de datos agrupados por día |
| GET | `/api/dashboard` | Hoy, próximos turnos, estudios pendientes y progreso de la medicación |
| GET/POST | `/api/diet` · `?from=&to=` | Comidas |
| PUT/DELETE | `/api/diet/{id}` | |
| PATCH | `/api/diet/{id}/completed` | `{ "completed": true }` |
| POST | `/api/diet/copy-week` | `{ from, to }` (lunes de cada semana): copia las comidas sin duplicar las que ya están → `{ copied, skipped }` |
| GET/POST/PUT/DELETE | `/api/studies[/{id}]` | Estudios médicos (mismo esquema, con `PATCH …/completed`) |
| GET/POST/PUT/DELETE | `/api/appointments[/{id}]` | Turnos (mismo esquema, con `PATCH …/completed`) |
| GET/POST/PUT/DELETE | `/api/medications[/{id}]` | Medicación con `times: ["08:00","20:00"]`, `startDate` y `endDate` opcional |
| PUT | `/api/medications/{id}/doses` | Marcar una toma: `{ date, time, taken }` |
| GET | `/api/medications/adherence?from&to` | Por día: tomas tomadas, debidas y las que faltaron (solo tomas ya pasadas, máximo 1 año) |
| GET/POST/PUT/DELETE | `/api/vitals/blood-pressure[/{id}]` | Presión: `{ systolic, diastolic, measuredAt: "2026-12-18T07:30", notes }`. `GET ?from&to` (fechas inclusivas, por defecto los últimos 30 días), de la más reciente a la más vieja |
| GET/POST/PUT/DELETE | `/api/vitals/glucose[/{id}]` | Glucosa: `{ value, measuredAt, moment?, notes }`, con `moment` = `FASTING` · `BEFORE_MEAL` · `AFTER_MEAL` · `BEDTIME` · `OTHER` |
| GET | `/api/vitals/latest` | Última presión y última glucosa (también vienen en `/api/dashboard`) |
| GET | `/api/telegram/status` | `{ linked, botConfigured, botUsername }` |
| POST/DELETE | `/api/telegram/link` | Vincular (`{ code }`) o desvincular |
| POST | `/api/telegram/webhook` | Uso exclusivo de Telegram (protegido con header secreto) |

Todo lo que no sea auth, `/api/time`, Swagger, health o webhook requiere `Authorization: Bearer <jwt>`. Cada consulta filtra por el usuario del token: pedir un ID de otra persona devuelve 404. Los errores siguen el formato [RFC 7807](https://www.rfc-editor.org/rfc/rfc7807) (`ProblemDetail`); los de validación incluyen `errors: { campo: mensaje }`.

---

## 5. Tests y CI

```bash
cd backend
./mvnw test        # necesita Docker corriendo (Testcontainers levanta un Postgres 16 real)

cd frontend
npm test           # Vitest: clasificación de mediciones, objetivos, fechas y ejes del gráfico
```

Backend: 71 tests. Frontend: 22 tests.

| Clase | Qué cubre |
|---|---|
| `AuthIntegrationTest` | Registro, login, email duplicado, credenciales inválidas, validaciones, endpoints protegidos, Swagger |
| `SwaggerProductionIntegrationTest` | Con `APP_ENV=prod`, Swagger y `/v3/api-docs` dan 404 y `/actuator/health` sigue respondiendo |
| `DietIntegrationTest`, `StudyIntegrationTest`, `AppointmentIntegrationTest` | CRUD completo, marcar como cumplido, validaciones y **aislamiento entre usuarios** |
| `MedicationIntegrationTest` | Varios horarios por día, marcar o desmarcar tomas, fechas de inicio y fin, horarios inválidos |
| `VitalsIntegrationTest` | CRUD de presión y glucosa, historial de más de una semana ordenado y filtrado por rango, sistólica mayor que diastólica, rangos válidos, fecha no futura, aislamiento entre usuarios y última medición en el dashboard |
| `WeekIntegrationTest` | Semana de lunes a domingo, indicador de hoy, agrupado por día, dashboard |
| `TelegramLinkIntegrationTest` | `/start` → código → vincular, código vencido o reutilizado, mover chat entre cuentas, secreto del webhook |
| `ReminderServiceIntegrationTest` | Envío a horario, **sin duplicados**, período de gracia, tomas ya tomadas, aviso previo de turnos y estudios, reintentos ante fallas, botón "Hecho" y rechazo de chats ajenos |
| `ReminderActionsTest` | Test unitario con Mockito del parseo del `callback_data` |
| `AccountIntegrationTest` | Perfil, objetivos y horarios, cambio de contraseña (invalida sesiones viejas), borrar cuenta |
| `LoginRateLimitIntegrationTest` | Bloqueo tras 5 intentos fallidos y desbloqueo pasado el tiempo |
| `PasswordResetIntegrationTest` | Código por Telegram, vencido, intentos máximos, cuentas sin Telegram |
| `JwtServiceTest` | Tokens válidos, vencidos y secreto de desarrollo rechazado en producción |
| `VitalsMessageParserTest`, `TelegramVitalsIntegrationTest` | Mensajes como `120/80` o `95 ayunas`, respuestas del bot y avisos de medición |
| `DietCopyWeekIntegrationTest`, `AdherenceIntegrationTest`, `TimeIntegrationTest` | Copiar semana, adherencia a la medicación, hora del servidor |

La llamada real a Telegram se reemplaza con `@MockitoBean TelegramClient`, y el reloj es un `Clock` fijo inyectable, así los tests de horarios son deterministas.

**GitHub Actions** (`.github/workflows/ci.yml`) corre en cada push y PR:
- `backend`: `./mvnw verify` con JDK 17 (Docker ya viene en `ubuntu-latest`, así que Testcontainers funciona sin configuración).
- `frontend`: `npm ci`, `npm test` y `npm run build` (type-check de TypeScript + build de producción).

---

## 6. Desplegar en Render + Supabase

Todo entra en los planes gratuitos. Esta sección es un resumen: el paso a paso completo, con Telegram, el cron para que no se duerma, la prueba final y los backups de producción, está en **[docs/DESPLIEGUE.md](docs/DESPLIEGUE.md)**.

### 6.1 Base de datos en Supabase

Detalle en el [paso 3 de la guía](docs/DESPLIEGUE.md#3-base-de-datos-en-supabase-10-min). En resumen:

1. Creá un proyecto en [supabase.com](https://supabase.com) (región South America, São Paulo).
2. **Apagá la Data API** (Project Settings → Data API). El backend no la usa, y si queda prendida expone las tablas de `public`.
3. En **Connect → Session pooler** copiá la conexión. No uses la *Direct connection* (solo IPv6, Render no llega) ni el *Transaction pooler* (puerto 6543):
   ```
   SPRING_DATASOURCE_URL=jdbc:postgresql://aws-0-sa-east-1.pooler.supabase.com:5432/postgres?sslmode=require
   SPRING_DATASOURCE_USERNAME=postgres.<id-del-proyecto>
   SPRING_DATASOURCE_PASSWORD=<clave de la base>
   ```
   Flyway crea las tablas solo en el primer arranque.

¿Por qué no Neon? El scheduler consulta la base cada minuto, así que la base queda prendida 24/7 (~182 CU-hours por mes), y el plan gratis de Neon da 100.

### 6.2 Backend en Render (Web Service con Docker)

1. Subí el repo a GitHub.
2. En [render.com](https://render.com): **New → Web Service** → elegí el repo.
3. Configuración:
   - **Root Directory:** `backend`
   - **Runtime:** Docker (detecta el `Dockerfile`)
   - **Health Check Path:** `/actuator/health`
4. **Environment** (las variables de la [sección 7](#7-variables-de-entorno)):
   ```
   SPRING_DATASOURCE_URL=jdbc:postgresql://aws-0-sa-east-1.pooler.supabase.com:5432/postgres?sslmode=require
   SPRING_DATASOURCE_USERNAME=...
   SPRING_DATASOURCE_PASSWORD=...
   APP_ENV=prod
   JWT_SECRET=<openssl rand -base64 48>
   APP_CORS_ORIGINS=https://pulsia.onrender.com      # URL del frontend (paso 6.3)
   TELEGRAM_BOT_TOKEN=...
   TELEGRAM_BOT_USERNAME=PulsitoAppBot
   TELEGRAM_MODE=webhook
   TELEGRAM_WEBHOOK_URL=https://pulsia-api.onrender.com   # la URL de ESTE servicio
   TELEGRAM_WEBHOOK_SECRET=<texto aleatorio: letras, números, _ o ->
   ```
   Render define `PORT` solo, y la app lo respeta.

### 6.3 Frontend en Render (Static Site)

1. **New → Static Site** → el mismo repo.
2. **Root Directory:** `frontend` · **Build Command:** `npm ci && npm run build` · **Publish Directory:** `dist`
3. **Environment:** `VITE_API_URL=https://pulsia-api.onrender.com`
4. **Redirects/Rewrites:** agregá `/*` → `/index.html` (acción **Rewrite**), para que funcionen las rutas de la SPA.

### ⚠️ Importante: el plan gratis de Render "se duerme"

Un Web Service gratuito se suspende tras ~15 minutos sin tráfico, y **mientras duerme el scheduler no corre**, así que no salen los recordatorios. La solución gratuita es mantenerlo despierto con un ping externo:

- Creá un cron gratuito en [cron-job.org](https://cron-job.org) (o UptimeRobot) que haga `GET https://pulsia-api.onrender.com/actuator/health` **cada 10 minutos**.
- Las 750 horas mensuales gratis de Render alcanzan para un servicio encendido 24/7.

Aunque se haya dormido un rato, el período de gracia de 15 minutos manda los avisos que quedaron pendientes en cuanto despierta.

### Otros entornos

Todo se configura por variables de entorno, así que corre igual en Railway, Fly.io, una VPS con `docker compose` o cualquier PaaS con Docker. Si no tenés URL pública, usá `TELEGRAM_MODE=polling`. En una VPS con `docker compose` y un solo dominio, el frontend con nginx ya reenvía `/api` al backend.

---

## 7. Variables de entorno

| Variable | Default | Descripción |
|---|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/salud` | URL JDBC de Postgres |
| `SPRING_DATASOURCE_USERNAME` / `_PASSWORD` | `salud` / `salud` | Credenciales de la base |
| `DB_POOL_SIZE` | `5` | Conexiones máximas (el Session pooler de Supabase free admite pocas) |
| `PORT` | `8080` | Puerto HTTP |
| `APP_ENV` | `dev` | Con `prod`, el backend no arranca si `JWT_SECRET` sigue con el valor de desarrollo, y Swagger queda apagado |
| `JWT_SECRET` | *(valor de desarrollo)* | **Obligatorio en producción.** Mínimo 32 caracteres |
| `LOGIN_MAX_ATTEMPTS` | `5` | Intentos fallidos de login antes de bloquear esa cuenta |
| `LOGIN_LOCK_MINUTES` | `15` | Minutos de bloqueo |
| `JWT_EXPIRATION_HOURS` | `168` | Duración de la sesión (7 días) |
| `APP_TIMEZONE` | `America/Argentina/Buenos_Aires` | Zona horaria de los recordatorios |
| `APP_CORS_ORIGINS` | `http://localhost:5173,http://localhost:3000` | Orígenes del frontend, separados por coma |
| `TELEGRAM_BOT_TOKEN` | *(vacío)* | Token de BotFather. Vacío = sin Telegram |
| `TELEGRAM_BOT_USERNAME` | *(vacío)* | Username del bot (para el link "Abrir @bot") |
| `TELEGRAM_MODE` | `polling` | `polling` · `webhook` · `disabled` |
| `TELEGRAM_WEBHOOK_URL` | *(vacío)* | URL pública base del backend (modo webhook) |
| `TELEGRAM_WEBHOOK_SECRET` | *(vacío)* | Secreto que Telegram manda en cada webhook (obligatorio en modo webhook) |
| `REMINDERS_ENABLED` | `true` | Prende o apaga el scheduler |
| `REMINDERS_CRON` | `0 * * * * *` | Frecuencia del scheduler (cada minuto) |
| `REMINDERS_LEAD_MINUTES` | `60` | Anticipación para turnos y estudios |
| `REMINDERS_GRACE_MINUTES` | `15` | Atraso máximo tolerado para enviar un aviso |
| `VITE_API_URL` *(frontend, en build)* | *(vacío = mismo origen)* | URL del backend |
| `BACKUP_KEEP_DAYS` *(docker compose)* | `14` | Días de backups que se conservan |

---

## 8. Modelo de datos y decisiones

```
users ─┬─< diet_entries         (entry_date, meal_type, description, completed)
       ├─< medical_studies      (study_date, study_time, name, notes, completed)
       ├─< doctor_appointments  (appointment_date, appointment_time, doctor, specialty, location, notes, completed)
       ├─< medications ─┬─< medication_times  (dose_time)          ← varios horarios por día
       │                └─< medication_logs   (log_date, scheduled_time, taken, taken_at)
       ├─< blood_pressure_readings (systolic, diastolic, measured_at, notes)
       ├─< glucose_readings        (value_mg_dl, measured_at, moment, notes)
       ├─< notification_logs    (type, reference_id, scheduled_for, sent, sent_at, attempts, last_error)
       └─< password_reset_codes (code_hash, expires_at, attempts, used)
telegram_link_codes             (code, chat_id, expires_at, used)

users también guarda: bp_reminder_time, glucose_reminder_time, target_systolic, target_diastolic,
target_glucose_fasting, target_glucose_after_meal, credentials_changed_at
```

Cambios respecto del modelo sugerido:

- **Fecha real en lugar de `día_semana` + `WeekPlan`.** Cada comida, estudio o turno guarda su `date`, y la semana se calcula (lunes a domingo de esa fecha). Así se puede navegar a semanas pasadas o futuras sin perder historial ni duplicar planes, y el scheduler sabe exactamente cuándo avisar.
- **Medicación recurrente:** se carga una vez con horarios (`medication_times`) y un rango `start_date`/`end_date` opcional (por ejemplo, un antibiótico por 7 días). `medication_logs` solo guarda las tomas marcadas.
- **`completed` en estudios y turnos,** para que funcione el botón "Hecho" de Telegram y para no avisar lo que ya se hizo.
- **`telegram_link_codes`:** códigos de un solo uso que vencen a los 15 minutos, para el flujo `/start` → código → app.
- **Signos vitales con fecha y hora completas (`measured_at`),** independientes de la semana, para ver la tendencia de varias semanas o meses. La sistólica tiene que ser mayor que la diastólica, los valores deben caer en rangos posibles y la fecha no puede ser futura (con 5 minutos de tolerancia por si el reloj del celular está adelantado). Las etiquetas Normal, Elevada y Alta son referencias orientativas para adultos que calcula el frontend; no se guardan ni reemplazan la indicación médica. Si la persona carga objetivos propios, las etiquetas pasan a ser "En tu objetivo" / "Sobre tu objetivo"; los valores altos (presión ≥ 140/90, glucosa ≥ 126 en ayunas o ≥ 200 post-comida), muy altos o bajos se marcan siempre como tales.
- **`notification_logs` con `attempts` y `last_error`,** para reintentar fallas sin duplicar envíos (restricción única).

### Estructura

```
pulsia/
├── backend/                     Spring Boot (paquetes por funcionalidad)
│   └── src/main/java/com/saludsemanal/
│       ├── auth/  security/  user/           JWT, registro, login, límite de intentos, recuperar contraseña
│       ├── account/                          perfil, objetivos, contraseña, borrar cuenta
│       ├── common/                           errores, hora del servidor
│       ├── config/                           propiedades, reloj, OpenAPI (Swagger apagado en prod)
│       ├── diet/  study/  appointment/       CRUD por usuario
│       ├── medication/                       medicación + tomas
│       ├── vitals/                           presión arterial y glucosa
│       ├── week/                             vista semanal y dashboard
│       ├── telegram/                         cliente Bot API, vinculación, webhook/polling
│       └── reminder/                         scheduler, notification log, botones "Hecho"
├── frontend/                    React + TS (Vite)
│   └── src/  pages/ (Hoy, Semana, Medicación, Signos, Informe, Telegram, Cuenta, Login)  components/
├── backups/                     dumps diarios (no se suben al repo)
├── docs/DESPLIEGUE.md           guía de despliegue paso a paso
├── scripts/seed_demo.py         cuenta demo con un mes de datos ficticios
├── docker-compose.yml
└── .github/workflows/ci.yml
```

---

## 9. Cuenta y seguridad

En la pantalla **Cuenta** (arriba a la derecha) cada persona puede:

- Cambiar su nombre y el tema (automático, claro u oscuro).
- Elegir a qué hora quiere el aviso de presión o glucosa y cargar **objetivos** indicados por su médico.
- Cambiar la contraseña. Las sesiones abiertas en otros dispositivos se cierran.
- **Borrar la cuenta** con todos sus datos (pide la contraseña; no se puede deshacer).

**Olvidé mi contraseña:** en el login, "¿Olvidaste tu contraseña?" manda un código de 6 dígitos por Telegram que vence a los 15 minutos (máximo 5 intentos). Solo funciona si la cuenta tiene Telegram vinculado; si no, alguien con acceso a la base tiene que resetearla.

**Límite de intentos:** tras 5 contraseñas incorrectas seguidas, esa cuenta queda bloqueada 15 minutos (responde 429). El contador vive en memoria, así que se reinicia si se reinicia el backend.

**Secreto JWT:** con `APP_ENV=prod` el backend se niega a arrancar si `JWT_SECRET` sigue siendo el de desarrollo.

**Swagger:** con `APP_ENV=prod`, Swagger UI y `/v3/api-docs` no se publican (devuelven 404), así el mapa de la API no queda expuesto.

---

## 10. Backups

Con `docker compose up`, el servicio `backup` hace un `pg_dump` al arrancar y después cada 24 horas, en `./backups/salud-AAAAMMDD-HHMM.dump`. Se borran solos los de más de `BACKUP_KEEP_DAYS` días (14).

Para restaurar uno (reemplaza los datos actuales):

```bash
docker compose exec -T db pg_restore -U salud -d salud --clean --if-exists < backups/salud-20261225-2244.dump
docker compose restart backend
```

Conviene copiar de vez en cuando la carpeta `backups` a otro lado (un disco externo o la nube): si se rompe la PC, los backups se pierden con ella. **Supabase gratis no hace backups de producción:** ver el [paso 10 de la guía de despliegue](docs/DESPLIEGUE.md#10-copias-de-seguridad-5-min-y-después-una-vez-por-semana).

---

## 11. Instalar en el celular

La app es una PWA: tiene manifiesto e íconos, así que se puede agregar a la pantalla de inicio y se abre a pantalla completa, sin la barra del navegador.

- **Android (Chrome):** menú ⋮ → **Instalar app** o **Agregar a la pantalla principal**.
- **iPhone (Safari):** botón Compartir → **Agregar a inicio**.

Chrome solo ofrece "Instalar" en sitios con HTTPS (o `localhost`). Entrando por la IP de la red (`http://192.168.x.x:3000`) se puede igual usar "Agregar a la pantalla principal", que crea el acceso directo.

Necesita conexión: no guarda datos sin internet.
