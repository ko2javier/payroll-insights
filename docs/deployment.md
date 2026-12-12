# Deployment

## Run it locally

Only Docker is needed: no Java, no Node, no secrets.

```bash
git clone <repository-url> payroll-insights
cd payroll-insights
docker compose up --build
```

Open **http://localhost:8095**. The first start loads 10,000 employees (a few seconds) before the
backend reports healthy; the frontend waits for it.

| What | Where |
|---|---|
| App | `http://localhost:8095` (change it with `FRONTEND_PORT=9000 docker compose up --build`) |
| API | the same origin, under `/api/` (nginx forwards it to the backend) |
| Data | PostgreSQL 18 in the `db` service, named volume `payroll-data`; no published port |

Useful commands:

```bash
docker compose ps                   # db and backend should say "healthy"
docker compose logs -f backend      # "Seeded 10000 employees" on the first start only
docker compose down                 # stop, keep the data
docker compose down -v              # stop and delete the data: the next start seeds again
```

### How the pieces fit

```
browser ──► nginx (frontend container, port 80, published on 127.0.0.1:8095)
              ├── /         Angular files; unknown paths fall back to index.html
              └── /api/     proxied to http://backend:8080/api/  (internal network only)
                              └── Spring Boot ──► PostgreSQL (db, internal network only)
```

- The backend publishes **no port**: only nginx can reach it. Swagger UI and `/actuator` are
  therefore not reachable from outside the containers.
- The app and the API share one origin, so there is no CORS: the session cookie and the CSRF token
  rely on it. In development `ng serve` does the same with `proxy.conf.json`.
- The backend runs as a non-root user, with `mem_limit: 512m` and a 384 MB heap.

## Deploy on a VPS behind a reverse proxy

The app has its own login ([0007](decisions/0007-session-login.md)). On a server reachable from the
internet, put it behind a reverse proxy that adds **TLS**: the session cookie is `Secure`, so browsers
only send it over HTTPS. The compose file already binds the app to `127.0.0.1`, so the only way in
from outside is through that proxy.

### 1. Start the app on the server

```bash
git clone <repository-url> payroll-insights
cd payroll-insights
# The HR manager's password, readable only by you; Compose reads .env on its own
printf 'HR_MANAGER_PASSWORD=%s
' "$(openssl rand -base64 18)" > .env && chmod 600 .env
docker compose up --build -d
curl -I http://127.0.0.1:8095     # 200 from the server itself
```

If port 8095 is taken, choose another one with `FRONTEND_PORT` and use it in the proxy below.

### 2. Point a domain at the server

Create an `A` record (and `AAAA` for IPv6) for your domain, for example `salary.example.com`,
pointing at the server's public IP. Open ports 80 and 443 in the firewall; nothing else is needed
for the app.

### 3a. Option A: Caddy (TLS certificates are automatic)

`/etc/caddy/Caddyfile`:

```caddyfile
salary.example.com {
    reverse_proxy 127.0.0.1:8095
}
```

```bash
sudo systemctl reload caddy
```

### 3b. Option B: nginx with Certbot

```bash
sudo apt install nginx certbot python3-certbot-nginx
```

`/etc/nginx/sites-available/salary`:

```nginx
server {
    listen 80;
    server_name salary.example.com;

    location / {
        proxy_pass http://127.0.0.1:8095;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

```bash
sudo ln -s /etc/nginx/sites-available/salary /etc/nginx/sites-enabled/
sudo nginx -t && sudo systemctl reload nginx
sudo certbot --nginx -d salary.example.com      # adds TLS and the redirect to https
```

### 4. Check it

```bash
curl -I https://salary.example.com                  # 200: the app, which opens on the login page
curl -I https://salary.example.com/api/employees     # 401: no data without a session
```

From another machine, `http://<server-ip>:8095` must **not** answer: the port only listens on
`127.0.0.1`. To confirm on the server, `ss -tlnp | grep 8095` should show `127.0.0.1:8095`, never
`0.0.0.0:8095`.

## Update to a new version

```bash
cd payroll-insights
git pull
docker compose up --build -d     # rebuilds the images; the volume and its data stay
```

## Back up and restore the data

`pg_dump` takes a consistent copy while the backend keeps running.

```bash
# Back up
docker compose exec -T db pg_dump -U payroll -Fc payroll > payroll-$(date +%F).dump

# Restore (replaces what is in the database)
docker compose stop backend
docker compose exec -T db pg_restore -U payroll -d payroll --clean --if-exists < payroll-YYYY-MM-DD.dump
docker compose start backend
```

## CI/CD

`.github/workflows/ci.yml`:

- **On every push and pull request (CI):** backend tests (`./gradlew test`, JUnit against PostgreSQL
  in Testcontainers) and frontend tests and production build (`npm ci`, `ng test`, `ng build`). A
  failing backend run keeps its HTML test report as a downloadable artifact.
- **On every push to `main` that passes them (CD):**
  1. `images`: both images to `ghcr.io/ko2javier/payroll-insights-backend` and `-frontend`, tagged
     `latest` and with the commit. The server never builds anything.
  2. `deploy`: copies `deploy/compose.yml` to the server, logs in to `ghcr.io` with the run's
     short-lived token into a temporary Docker config (deleted at the end, so nothing is left on
     the server and the login other repos' deploys use is never touched), pulls the images of that
     commit, starts them, and waits for
     `/api/auth/me` to answer 401 through the frontend's nginx: proof that Spring is up behind it.
     Three minutes without it and the run fails, printing the backend's logs.

`deploy/compose.yml` is the production setup: the two images, the server's shared PostgreSQL
(`ko2-postgres` on the `ko2-db` network, database `payroll`), and the app on `127.0.0.1:8096` behind
the host's nginx. The secrets stay on the server, in `.env` next to it (`DB_PASSWORD`,
`HR_MANAGER_PASSWORD`, mode 600). The repository needs three Actions secrets: `DEPLOY_HOST`,
`DEPLOY_USER`, `DEPLOY_SSH_KEY`.

## Possible improvements

- **Scheduled backups** (the `pg_dump` above, run by cron and copied off the server).

