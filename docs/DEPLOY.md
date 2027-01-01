# Despliegue — Banco de Anteojos

Producción en **DonWeb Cloud Server** (VPS Ubuntu 24.04, 2 vCPU, 2 GB RAM + 2 GB swap) con
**Docker Compose + Caddy**. El servidor ya está preparado con `deploy/setup-server.sh` (solo
documentación: no hay que volver a correrlo).

## Arquitectura

`docker-compose.prod.yml` levanta 3 servicios en `/opt/banco-anteojos`:

| Servicio | Imagen | Puertos publicados | Memoria |
|---|---|---|---|
| `db` | `postgres:16-alpine` | solo `127.0.0.1:5432` del servidor, para túnel SSH (Docker se saltea UFW: **nunca** publicarlo en `0.0.0.0`) | 512m |
| `api` | `ghcr.io/ivanochoa229/banco-anteojos-api` (`backend/Dockerfile`, Spring Boot, perfil `prod`) | ninguno | 1g |
| `web` | `ghcr.io/ivanochoa229/banco-anteojos-web` (`frontend/Dockerfile`, build de React + Caddy) | 80, 443/tcp, 443/udp | 256m |

Las imágenes de `api` y `web` **no se compilan en el servidor**: las compila GitHub Actions y las
sube a GitHub Container Registry con el SHA del commit como tag. El servidor solo las descarga
(`IMAGE_TAG` en el `.env` dice qué versión corre). El repo clonado en el servidor sigue haciendo
falta por el compose, el `Caddyfile` (montado en `web`) y `deploy/deploy.sh`.

URLs:
- `https://${DOMAIN}` → frontend React (Caddy sirve `dist/`, con fallback SPA a `index.html`).
- `https://api.${DOMAIN}` → API (Caddy hace reverse proxy a `api:8080`). Actuator responde 404.
- Webhook de 17TRACK: **`POST https://api.${DOMAIN}/v1/shipments/webhook`** (público; se autentica
  por la firma del push con `TRACK17_API_KEY`).

Caddy obtiene y renueva solo los certificados de Let's Encrypt. El volumen `caddy_data` guarda los
certificados: **no borrarlo** (Let's Encrypt limita las emisiones).

## Variables de entorno (`/opt/banco-anteojos/.env`)

Plantilla: `.env.prod.example`. El contenedor `api` recibe **solo** las variables listadas en su
bloque `environment:` del compose: agregar una variable al `.env` no alcanza para que llegue a Spring.

| Variable | Obligatoria | Notas |
|---|---|---|
| `DOMAIN` | sí | Hoy `201-32-131-186.sslip.io`. |
| `ACME_EMAIL` | recomendada | Avisos de Let's Encrypt. |
| `DB_PASSWORD` | sí | `openssl rand -base64 32` |
| `JWT_SECRET` | sí | Clave HMAC: **al menos 32 bytes**. `openssl rand -base64 32` |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | sí (primer arranque) | Admin inicial: se crea si no existe ningún ADMIN. La app todavía no permite cambiar contraseñas, así que elegí una definitiva. |
| `R2_*` | sí | Bucket de **producción**, privado (se sirve con URLs firmadas), token restringido a ese bucket. |
| `TRACK17_API_KEY` | para logística | También firma los webhooks entrantes. |
| `MAIL_*` | no | SMTP de notificaciones de turnos (RF-22). `MAIL_HOST` vacío = desactivadas. |

## Acceso

```bash
# ~/.ssh/config en la PC del desarrollador
Host banco
    HostName 201.32.131.186
    Port 5151
    User deploy
    IdentityFile ~/.ssh/id_ed25519
```

Cada integrante usa **su propia clave**: se agrega su `.pub` como una línea más en
`/home/deploy/.ssh/authorized_keys`. Respaldo de acceso: consola web del panel DonWeb (usuario
`deploy` con su contraseña).

## Primer despliegue

```bash
ssh banco
# Deploy key de solo lectura para GitHub
ssh-keygen -t ed25519 -C "deploy-banco" -f ~/.ssh/github_deploy -N ""
cat ~/.ssh/github_deploy.pub     # → GitHub: repo → Settings → Deploy keys (sin write access)
printf "Host github.com\n  IdentityFile ~/.ssh/github_deploy\n" >> ~/.ssh/config

git clone git@github.com:ivanochoa229/banco_de_anteojos.git /opt/banco-anteojos
cd /opt/banco-anteojos
cp .env.prod.example .env && chmod 600 .env
openssl rand -base64 32          # x2: DB_PASSWORD y JWT_SECRET
nano .env

docker compose -f docker-compose.prod.yml up -d --build
docker compose -f docker-compose.prod.yml logs -f api   # Flyway + "Started ..."
```

Probar: `https://<DOMAIN>` → login con el admin inicial.
Después: registrar en 17TRACK la URL del webhook (`https://api.<DOMAIN>/v1/shipments/webhook`).

## Alta de operadores (DBA)

La base arranca sin operadores (la migración inicial no siembra usuarios). Los da de alta el DBA
directo en Postgres. `password_hash` tiene que ser un hash **BCrypt**, nunca la contraseña en claro:

```bash
# Generar el hash sin instalar nada (Spring acepta el prefijo $2y$ que produce htpasswd).
# Ojo: la contraseña queda en el historial del shell; borrala después con `history -d`.
docker run --rm httpd:2-alpine htpasswd -bnBC 10 "" 'LaContraseña' | tr -d ':\n'; echo

docker compose -f docker-compose.prod.yml exec db psql -U banco_app -d banco_anteojos
```

```sql
-- Email en minúsculas: el login lo normaliza antes de buscarlo.
INSERT INTO users (name, email, password_hash, role, is_active, created_at)
VALUES ('Nombre Apellido', 'persona@fundacion.org', '<hash>', 'OPERATOR', true, now());

-- Dar de baja (no se borra: las acciones quedan asociadas al usuario).
UPDATE users SET is_active = false WHERE email = 'persona@fundacion.org';
```

## Acceso a la base con pgAdmin (túnel SSH)

Postgres escucha solo en `127.0.0.1:5432` **del servidor**: desde Internet no existe. Para llegar
hace falta entrar al VPS por SSH (puerto 5151, solo con clave autorizada) y abrir un túnel.

1. En tu PC, abrí el túnel y dejá la terminal abierta mientras lo uses (`Ctrl+C` lo cierra):
   ```bash
   ssh -N -o ExitOnForwardFailure=yes -L 127.0.0.1:15432:127.0.0.1:5432 banco
   ```
   Escucha solo en `127.0.0.1` de tu PC: no lo ven ni tu red local ni tus otros contenedores.
   No uses `0.0.0.0` ni la IP de `docker0`.
2. En pgAdmin (sin la pestaña *SSH Tunnel*): host `127.0.0.1`, puerto `15432`, base
   `banco_anteojos`, usuario `banco_app`, contraseña = `DB_PASSWORD` del `.env`.

Si pgAdmin corre en Docker, tiene que usar la red del host para ver el `127.0.0.1` de tu PC:

```yaml
# docker-compose.yml del pgAdmin local
services:
  pgadmin:
    image: dpage/pgadmin4
    network_mode: host            # ve el 127.0.0.1 de la PC (y el túnel)
    environment:
      PGADMIN_DEFAULT_EMAIL: tu@email.com
      PGADMIN_DEFAULT_PASSWORD: cambiar
      PGADMIN_LISTEN_ADDRESS: 127.0.0.1   # la UI tampoco queda expuesta a la red local
      PGADMIN_LISTEN_PORT: 5050           # http://localhost:5050
    volumes:
      - pgadmin_data:/var/lib/pgadmin
volumes:
  pgadmin_data:
```

**Cuidado:** `banco_app` es superusuario y son datos reales, todavía sin backups automáticos.
Abrí el túnel solo cuando lo necesites.

## Actualizar a una versión nueva

### Automático (GitHub Actions)

`.github/workflows/deploy.yml` despliega solo cada merge a `main`:

1. El push a `main` dispara **Main protection** (tests del backend + build del front).
2. Si pasa, **Deploy** compila las imágenes de `api` y `web` en el runner de GitHub y las sube a
   `ghcr.io` con el tag `<sha>`. El front se compila con `VITE_API_URL=https://api.<DOMAIN>`,
   tomando la **variable `DOMAIN` del repo**.
3. Después entra por SSH al VPS y corre `deploy/deploy.sh <sha>`: `git fetch`,
   `git merge --ff-only`, escribe `IMAGE_TAG=<sha>` en el `.env`, `docker compose pull api web`,
   `docker compose up -d`, `docker image prune -af` y espera a que `https://api.${DOMAIN}`
   responda (si en 3 minutos no responde, muestra los logs de `api` y el job falla).
4. Si entretanto entró otro merge, se saltea el commit viejo: solo se despliega la punta de
   `main`, y nunca un commit que todavía no pasó los tests.

Los deploys van en fila (nunca dos a la vez). También se puede lanzar a mano:
Actions → Deploy → *Run workflow* (rama `main`). Mientras se recrean los contenedores hay
unos segundos de corte.

La clave SSH de GitHub **solo puede ejecutar `deploy.sh`**: en `authorized_keys` va con
`restrict,command=...`, así que aunque se filtre no da una shell en el servidor.

#### Configuración inicial (una sola vez)

1. Mergear el PR que agrega el workflow y traer el script al servidor (el workflow lo necesita ya
   presente):
   ```bash
   ssh banco 'cd /opt/banco-anteojos && git pull'
   ```
2. En tu PC, generar una clave exclusiva para GitHub Actions (sin passphrase):
   ```bash
   ssh-keygen -t ed25519 -C "github-actions-deploy" -f gha_deploy -N ""
   ```
3. En el servidor, agregar la pública como una línea más de `/home/deploy/.ssh/authorized_keys`,
   **con el prefijo** que la limita al script:
   ```
   restrict,command="/opt/banco-anteojos/deploy/deploy.sh" ssh-ed25519 AAAA... github-actions-deploy
   ```
4. Obtener la huella del servidor para que el runner no acepte un host falso:
   ```bash
   ssh-keyscan -p 5151 -t ed25519 201.32.131.186
   # Comparar con lo que muestra el servidor:  ssh banco 'ssh-keygen -lf /etc/ssh/ssh_host_ed25519_key.pub'
   ```
5. En GitHub: Settings → Secrets and variables → Actions → pestaña *Variables* → variable de
   repositorio `DOMAIN` con el **mismo valor** que `DOMAIN` en el `.env` del servidor
   (hoy `201-32-131-186.sslip.io`).
6. En GitHub: Settings → Environments → *New environment* `production`:
   - *Deployment branches and tags*: solo `main`.
   - Secrets: `VPS_SSH_KEY` (contenido completo de `gha_deploy`, la **privada**) y
     `VPS_KNOWN_HOSTS` (la línea que devolvió `ssh-keyscan`).
   - Opcional: *Required reviewers* si se quiere aprobar cada deploy a mano.
7. Borrar `gha_deploy` y `gha_deploy.pub` de la PC.
8. Probar con Actions → Deploy → *Run workflow*.
9. Después del primer deploy, hacer **públicos** los dos paquetes (perfil de GitHub → Packages →
   `banco-anteojos-api` / `banco-anteojos-web` → Package settings → *Change visibility*). El repo
   ya es público y las imágenes no llevan secretos (se inyectan por el `.env` al arrancar), así el
   servidor las descarga sin token. Si se prefiere dejarlos privados: en el servidor,
   `docker login ghcr.io -u <usuario>` con un token *classic* con solo `read:packages`.
   Si el primer `pull` falla con `denied`, es esto: hacerlos públicos y relanzar el workflow.
10. Liberar el caché de builds que quedó de cuando se compilaba en el servidor:
    `ssh banco 'docker builder prune -af'`.

Para revocar el acceso de GitHub: borrar esa línea de `authorized_keys`.

### Manual

```bash
ssh banco
/opt/banco-anteojos/deploy/deploy.sh        # despliega la punta de origin/main
```

Necesita que las imágenes de ese commit ya estén en `ghcr.io` (las sube el workflow). El script
hace `git merge --ff-only`: si alguien editó archivos versionados en el servidor, falla en vez de
pisarlos (`git status` para ver qué cambió).

**Emergencia (GitHub Actions caído):** compilar en el servidor, como antes. Es lento y usa
mucha memoria con la app corriendo:

```bash
cd /opt/banco-anteojos && git pull
docker compose -f docker-compose.prod.yml up -d --build   # pisa localmente el tag de IMAGE_TAG
```

El siguiente deploy automático vuelve a las imágenes de `ghcr.io`.

## Cambiar al dominio definitivo

1. Registros DNS: `A @ → 201.32.131.186` y `A api → 201.32.131.186`.
2. Editar `DOMAIN` en `/opt/banco-anteojos/.env` **y** la variable `DOMAIN` del repo en GitHub
   (los dos con el mismo valor).
3. Actions → Deploy → *Run workflow*. Hace falta un build nuevo: `VITE_API_URL` se inyecta en el
   build del frontend. `FRONTEND_URL` (el origen CORS del backend) sale del `DOMAIN` del `.env`.
4. Actualizar la URL del webhook en 17TRACK y el CORS del bucket R2.

## Validación local (antes de subir cambios de deploy)

```bash
# Con un .env de prueba (copiado de .env.prod.example, valores dummy):
docker compose -f docker-compose.prod.yml config > /dev/null && echo "compose OK"
docker compose -f docker-compose.prod.yml build
docker run --rm -v "$PWD/Caddyfile:/etc/caddy/Caddyfile:ro" \
  -e DOMAIN=example.test -e ACME_EMAIL=test@example.test \
  caddy:2-alpine caddy validate --config /etc/caddy/Caddyfile
```

Prueba con memoria limitada (512 MB para la API, sin swap):

```bash
cp .env.local.example .env.local
docker compose -f docker-compose.local.yml --env-file .env.local up --build
docker stats banco-api banco-db
```

## Comandos útiles

```bash
docker compose -f docker-compose.prod.yml ps
docker compose -f docker-compose.prod.yml logs -f --tail=100 api
docker stats
sudo ufw status
```

## Notas técnicas

- Las subidas (PDF de ANSES, recetas, fotos) se procesan en memoria (`MultipartFile.getBytes()`),
  con límite de 15 MB en Spring y en Caddy. Con el tráfico esperado y 512 MB de heap no es un
  problema; si crece la concurrencia de subidas, pasar a streams.

## Pendientes

- Backup diario de Postgres cifrado → bucket R2 separado (script + cron, por hacer).
- Dominio definitivo.
- Bucket R2 de producción con token restringido y CORS con el dominio del frontend.
  El CORS tiene que permitir `GET` desde ese origen (y desde `http://localhost:5173` en el bucket de
  desarrollo): sin eso no funciona "Editar recorte", que baja la foto del marco desde el navegador.
