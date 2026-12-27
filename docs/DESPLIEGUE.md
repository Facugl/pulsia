# Despliegue paso a paso

Checklist para pasar de "anda en mi PC" a "anda en internet": repositorio en GitHub, base en Supabase, backend y frontend en Render, y Telegram en modo webhook. Todo entra en planes gratuitos. Tiempo estimado: 1 a 1,5 horas.

Orden: **1. Git local → 2. GitHub → 3. Supabase → 4. Backend en Render → 5. Frontend en Render → 6. Unir las dos URLs → 7. Telegram → 8. Mantenerlo despierto → 9. Probar → 10. Copias de seguridad.**

> **¿Por qué Supabase y no Neon?** El backend revisa los recordatorios cada minuto, así que la base está prendida todo el mes. Eso son unas 182 CU-hours, y el plan gratis de Neon da 100: la base se cortaría alrededor del día 16. La base gratis de Supabase no se cobra por horas: queda prendida mientras se use.

---

## 1. Repositorio local (10 min)

En una terminal (Git Bash o PowerShell), en la carpeta del proyecto:

```bash
cd <carpeta-del-proyecto>    # por ejemplo C:/Users/<tu-usuario>/Desktop/pulsia

git init -b main
git config user.name     # si no muestra nada: git config --global user.name "Tu Nombre"
git config user.email    # ídem con --global user.email "tu@mail.com"

git add .
git status               # REVISAR antes de seguir (ver abajo)
```

En `git status` **no** tienen que aparecer:

- `.env` (tiene el token del bot)
- `backups/` (tiene datos de salud)
- `frontend/node_modules/`, `frontend/dist/` y `backend/target/`

Si aparece alguno, frená: falta en `.gitignore`.

Antes del commit, marcá `mvnw` como ejecutable. Windows no guarda ese permiso, y sin él GitHub Actions falla con "Permission denied":

```bash
git update-index --chmod=+x backend/mvnw
git commit -m "Pulsia: primera versión"
```

## 2. Repositorio en GitHub (5 min)

Ya tenés `gh` con la sesión iniciada. Te recomiendo que el repo sea **privado**. No tiene datos personales, pero es una app de salud y no hace falta que sea público.

```bash
gh repo create pulsia --private --source=. --remote=origin --push
```

Después:

```bash
gh run watch          # o mirá la pestaña Actions en GitHub
```

Los dos jobs (`backend` y `frontend`) tienen que quedar en verde. El de backend tarda unos 3 o 4 minutos porque levanta un Postgres con Testcontainers. Si falla con "Permission denied" en `./mvnw`, te salteaste el `update-index` del paso 1. Hacelo, después `git commit -m "mvnw ejecutable"` y `git push`.

## 3. Base de datos en Supabase (10 min)

1. Entrá a [supabase.com](https://supabase.com) con tu cuenta de GitHub y creá un proyecto (**New project**):
   - **Nombre:** `pulsia`
   - **Database password:** tocá **Generate a password** y guardala en un lugar seguro. Se usa en el punto 4, y Supabase no la vuelve a mostrar.
   - **Region:** por defecto dice "Americas", que puede quedar en Estados Unidos. Tocá **Need a specific region?** y elegí **South America (São Paulo)** (`sa-east-1`).
   - **Data access:**
     - **Enable Data API**: **destildado** (ver el punto 2).
     - **Grant API access to new tables automatically**: destildado.
     - **Enable RLS on new tables automatically**: **tildado**. Es una segunda protección por si la Data API se prende alguna vez. Al backend no le afecta, porque es el dueño de las tablas.
   - **Advanced configuration:** dejala como viene.
2. **Apagá la Data API. Este paso es obligatorio.** Supabase publica solo una API REST sobre las tablas del esquema `public`, y Flyway crea ahí las tablas de la app. Nuestro backend no la usa: si queda prendida, cualquiera que consiga la clave pública del proyecto podría leer o modificar los datos de salud.
   - Andá a **Project Settings → Data API** y apagá **Enable Data API**. Si lo desmarcaste al crear el proyecto, revisá que siga apagado.
3. Arriba de todo, tocá **Connect**, entrá a la pestaña **Direct** (*Connection string*) y en el desplegable **Method** elegí **Session pooler**. La pestaña *Framework*, que se abre primero, muestra un cartel "Database access requires the Data API": **no toques "Enable Data API"**, porque es para librerías cliente que este backend no usa. El desplegable tiene dos opciones más; no uses ninguna de esas:
   - **Direct connection** funciona solo por IPv6, y Render no tiene salida IPv6.
   - **Transaction pooler** (puerto 6543) no se lleva bien con Flyway ni con Hibernate.

   Copiá host, puerto (`5432`), base (`postgres`) y usuario. El usuario tiene la forma `postgres.<id-del-proyecto>`.
4. Armá las tres variables para Render. Guardalas en un lugar seguro, no en el repo. Copiá el host tal cual: puede empezar con `aws-0-` o `aws-1-`.
   ```
   SPRING_DATASOURCE_URL=jdbc:postgresql://aws-0-sa-east-1.pooler.supabase.com:5432/postgres?sslmode=require
   SPRING_DATASOURCE_USERNAME=postgres.<id-del-proyecto>
   SPRING_DATASOURCE_PASSWORD=<la del punto 1>
   ```

Las tablas se crean solas en el primer arranque del backend (Flyway). **No crees tablas a mano en el panel de Supabase:** si el esquema `public` no está vacío, Flyway no arranca.

**Pausa por inactividad:** Supabase pausa los proyectos gratis que pasan una semana sin actividad. El backend consulta la base cada minuto, así que mientras esté despierto (paso 8) no debería pasar. Si igual se pausa, entrá al panel y tocá **Restore project**: los datos no se pierden.

## 4. Backend en Render (15 min + el primer build)

1. Antes, generá dos secretos. En Git Bash:
   ```bash
   openssl rand -base64 48    # → JWT_SECRET
   openssl rand -hex 24       # → TELEGRAM_WEBHOOK_SECRET (solo letras y números)
   ```
   En PowerShell, si no tenés openssl:
   ```powershell
   [Convert]::ToBase64String((1..48 | % { Get-Random -Max 256 }) -as [byte[]])
   -join ((1..48) | % { '{0:x}' -f (Get-Random -Max 16) })
   ```
2. En [render.com](https://render.com), entrá con GitHub, elegí **New → Web Service** y conectá el repo `pulsia`.
3. Configuración:
   - **Name:** `pulsia-api`. La URL va a ser `https://pulsia-api.onrender.com`; si el nombre está ocupado, Render te da otra, así que anotala.
   - **Region:** **Virginia (US East)**. Render no tiene región en Sudamérica, y Virginia es la más cercana a Supabase en São Paulo: cada consulta a la base tarda menos que desde Oregon.
   - **Root Directory:** `backend`
   - **Runtime:** Docker
   - **Instance type:** Free
   - **Health Check Path** (en Advanced): `/actuator/health`
4. **Environment variables.** La de CORS se completa en el paso 6 y las del webhook en el paso 7, cuando sepas las URLs:
   ```
   APP_ENV=prod
   JWT_SECRET=<el que generaste>
   SPRING_DATASOURCE_URL=<de Supabase, paso 3>
   SPRING_DATASOURCE_USERNAME=<de Supabase, paso 3>
   SPRING_DATASOURCE_PASSWORD=<de Supabase, paso 3>
   DB_POOL_SIZE=5
   APP_TIMEZONE=America/Argentina/Buenos_Aires
   TELEGRAM_BOT_TOKEN=<el de tu .env>
   TELEGRAM_BOT_USERNAME=<el de tu .env>
   TELEGRAM_MODE=disabled          # por ahora; se cambia en el paso 7
   ```
5. **Create Web Service.** El primer build tarda unos 5 a 10 minutos. En los logs buscá `Successfully applied 3 migrations` y `Started PulsiaApplication`.
6. Probalo: abrí `https://<tu-backend>.onrender.com/actuator/health`. Tiene que decir `{"status":"UP"}`.

Con `APP_ENV=prod`, si te olvidás el `JWT_SECRET`, el backend no arranca. Es a propósito.

## 5. Frontend en Render (10 min)

1. **New → Static Site**, mismo repo.
2. Configuración:
   - **Name:** `pulsia` (→ `https://pulsia.onrender.com`)
   - **Root Directory:** `frontend`
   - **Build Command:** `npm ci && npm run build`
   - **Publish Directory:** `dist`
3. **Environment:**
   - `VITE_API_URL=https://<tu-backend>.onrender.com`, sin `/` al final.
   - `NODE_VERSION=22`, la misma que usa el CI. Vite 8 necesita un Node reciente, y Render podría usar uno más viejo por defecto.
4. Después de crearlo, en **Redirects/Rewrites** agregá:
   - **Source:** `/*`
   - **Destination:** `/index.html`
   - **Action:** **Rewrite**

   Sin esto, recargar la página en `/semana` da 404.
5. En **Headers** agregá dos reglas para `/manifest.webmanifest`: `Content-Type: application/manifest+json` y `Cache-Control: no-cache`. Render lo sirve por defecto como binario genérico, y con el tipo correcto el "Instalar app" del celular funciona sin vueltas.

Si cambiás `VITE_API_URL` después, hacé **Manual Deploy → Clear build cache & deploy**: la variable se graba en el build.

## 6. Unir frontend y backend (2 min)

En el backend de Render (**Environment**) agregá esta variable, que guarda y redespliega solo:

```
APP_CORS_ORIGINS=https://<tu-frontend>.onrender.com
```

Probá: abrí el frontend, creá tu cuenta y cargá algo. Si el login dice "Failed to fetch" o hay un error de CORS en la consola, revisá que esa URL sea exacta: con `https`, sin `/` al final.

## 7. Telegram en modo webhook (10 min)

**Un bot por entorno.** Un bot no puede estar en *polling* (tu PC) y en *webhook* (producción) a la vez. Lo más simple es usar dos bots:
- **Pulsito**, el bot de producción, por ejemplo `@PulsitoAppBot`. Va en Render.
- Un bot de prueba para tu PC, por ejemplo el que ya tenías, renombrado `Pulsito (prueba)`. Queda en el `.env` local, en modo `polling`.

### 7.1 Crear a Pulsito en @BotFather

1. `/newbot` → nombre `Pulsito` → un usuario que termine en `bot`, como `PulsitoAppBot` (`@PulsitoBot` y `@PulsiaBot` ya están tomados). Guardá el token en un lugar seguro.
2. Dale identidad. Cada comando te pide elegir el bot y después el texto:
   - `/setdescription`: lo que se ve antes de tocar **Iniciar**, por ejemplo: *Soy Pulsito, el asistente de Pulsia 💊 Te aviso cuándo tomar la medicación y te recuerdo turnos y estudios. También podés mandarme tu presión (120/80) o tu glucosa (95 ayunas).*
   - `/setabouttext`: hasta 120 caracteres, por ejemplo: *Asistente de Pulsia: recordatorios de salud y registro de presión y glucosa.*
   - `/setcommands`, las dos líneas en un solo mensaje:
     ```
     start - Obtener el código para vincular tu cuenta
     ayuda - Qué le podés mandar a Pulsito
     ```
   - `/setuserpic` (opcional): mandá `frontend/public/icon-512.png` como foto, no como archivo.

### 7.2 Configurar Render

En el backend (**Environment**), todo de una vez:

```
TELEGRAM_BOT_TOKEN=<token de Pulsito>
TELEGRAM_BOT_USERNAME=PulsitoAppBot          # sin @
TELEGRAM_MODE=webhook
TELEGRAM_WEBHOOK_URL=https://<tu-backend>.onrender.com     # sin /api/... ni / al final
TELEGRAM_WEBHOOK_SECRET=<el que generaste>
```

### 7.3 Probar

En los logs tiene que aparecer `Webhook de Telegram registrado en ...`. En la app desplegada, el cartel amarillo de **Telegram** desaparece. Tocá **Abrir @PulsitoAppBot → /start**, pegá el código y probá mandarle `120/80`.

Como las cuentas de producción son nuevas, cada persona tiene que vincular Telegram otra vez.

## 8. Que no se duerma (5 min)

Render apaga el servicio gratis después de unos 15 minutos sin visitas, y dormido no manda recordatorios. En [cron-job.org](https://cron-job.org) (gratis):

- **URL:** `https://<tu-backend>.onrender.com/actuator/health`
- **Frecuencia:** cada 10 minutos

Las 750 horas gratis por mes de Render alcanzan para tenerlo prendido todo el mes.

## 9. Prueba final (10 min)

- [ ] Crear cuenta, cerrar sesión y volver a entrar.
- [ ] Cargar una medicación con un horario dentro de 3 o 4 minutos, y ver que llegue el aviso por Telegram y que el botón ✅ Hecho la marque.
- [ ] Mandarle `95 ayunas` al bot y verlo en **Signos**.
- [ ] En **Cuenta**, cargar objetivos y horario de aviso de presión.
- [ ] Abrir el informe y guardarlo como PDF.
- [ ] "¿Olvidaste tu contraseña?" con Telegram vinculado.
- [ ] En el celular, entrar a la URL del frontend y elegir **Instalar app** o **Agregar a la pantalla principal**. Con HTTPS, Chrome ya ofrece instalarla.
- [ ] Pasarle la URL a la otra persona para que cree su cuenta.
- [ ] Abrir `https://<tu-backend>.onrender.com/swagger-ui.html`: tiene que dar 404. Con `APP_ENV=prod`, Swagger queda apagado.

## 10. Copias de seguridad (5 min, y después una vez por semana)

**Supabase gratis no hace backups.** El contenedor `backup` del `docker-compose.yml` respalda solo la base local, no la de producción. Una vez por semana, con Docker Desktop prendido, corré esto desde la carpeta del proyecto en Git Bash. Usá la URL del Session pooler en formato `postgresql://`, la que tiene usuario y clave:

```bash
mkdir -p backups
docker run --rm postgres:17-alpine pg_dump -Fc \
  "postgresql://postgres.<id-del-proyecto>:<clave>@aws-0-sa-east-1.pooler.supabase.com:5432/postgres?sslmode=require" \
  > "backups/prod-$(date +%Y%m%d).dump"
```

Queda en `backups/`, que está en `.gitignore`. Si `pg_dump` dice `server version mismatch`, cambiá `postgres:17-alpine` por la versión que muestra Supabase en **Project Settings → Infrastructure**.

Para restaurar, después de que el backend creó las tablas en una base vacía:

```bash
docker run --rm -i postgres:17-alpine pg_restore --no-owner --no-acl --clean --if-exists \
  -d "postgresql://postgres.<id-del-proyecto>:<clave>@aws-0-sa-east-1.pooler.supabase.com:5432/postgres?sslmode=require" \
  < backups/prod-AAAAMMDD.dump
```

---

## Opcional: llevar tus datos locales a producción

Producción arranca vacía, que es lo más simple. Si querés pasar lo que cargaste en tu PC, primero borrá la cuenta demo (`demo@salud.test`) en local, desde **Cuenta → Eliminar mi cuenta** entrando con ella. Después:

```bash
# 1) Volcar la base local, solo datos, sin tablas de Flyway
docker compose exec -T db pg_dump -U salud -d salud --data-only --exclude-table=flyway_schema_history -Fc > local.dump

# 2) Cargarla en Supabase, después de que el backend ya creó las tablas (paso 4).
#    Con la URL del Session pooler en formato postgresql://, la que tiene usuario y clave:
#    pg_restore carga primero users y después el resto, así que las claves foráneas no fallan.
docker run --rm -i postgres:17-alpine pg_restore --no-owner --no-acl \
  -d "postgresql://postgres.<id-del-proyecto>:<clave>@aws-0-sa-east-1.pooler.supabase.com:5432/postgres?sslmode=require" < local.dump
```

Hacelo **antes** de crear cuentas en producción, para que no choquen los IDs. Después borrá `local.dump`: tiene tus datos de salud.

## Opcional: dominio propio

En Render, **Settings → Custom Domains** del frontend. Agregás un registro CNAME en tu proveedor de dominio y actualizás `APP_CORS_ORIGINS`.

## Si algo falla

| Síntoma | Causa probable |
|---|---|
| CI: `./mvnw: Permission denied` | Falta `git update-index --chmod=+x backend/mvnw` |
| Backend no arranca: "JWT_SECRET de desarrollo" | Falta `JWT_SECRET` con `APP_ENV=prod` |
| Backend: `Network is unreachable` o timeout al conectar | Usaste la *Direct connection* (solo IPv6): cambiá a la del **Session pooler** |
| Backend: `prepared statement "S_1" already exists` | Usaste el *Transaction pooler* (puerto 6543): cambiá al **Session pooler** (puerto 5432) |
| Backend: `password authentication failed` | El usuario tiene que ser `postgres.<id-del-proyecto>`, no `postgres` solo |
| Flyway: `Found non-empty schema(s) "public"` | Se crearon tablas a mano en Supabase: borralas, o usá un proyecto nuevo |
| La app deja de andar y Supabase dice *Paused* | Pasó una semana sin actividad: **Restore project** en el panel, y revisá el cron del paso 8 |
| Login: "Failed to fetch" / CORS | `APP_CORS_ORIGINS` distinto de la URL exacta del frontend |
| Recargar `/semana` da 404 | Falta el Rewrite `/*` → `/index.html` |
| El bot no responde en producción | `TELEGRAM_MODE` no está en `webhook`, o tu PC usa el mismo bot en polling (usá un bot de prueba distinto) |
| Los avisos llegan tarde o no llegan | El servicio se durmió: revisar el cron del paso 8 |
| Primera carga muy lenta (~30 s) | Render estaba dormido; con el cron no debería pasar |
