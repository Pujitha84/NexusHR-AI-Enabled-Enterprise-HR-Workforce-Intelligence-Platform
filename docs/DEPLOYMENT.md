# Deployment guide

## 1. Render (free, quickest public demo)

1. Push the repository to GitHub and merge to the branch Render deploys (`main` by default). Render only sees what is on GitHub.
2. In Render choose **New > Blueprint** and select the repo. It reads `render.yaml` and creates the web service (from the `Dockerfile`) and a Postgres database.
3. When asked, enter `HR_EMAIL` and `HR_PASSWORD` for your real admin account.
4. After the first deploy open the service URL. `DEMO_DATA=true` loads sample data and shows the demo logins on the login page. Demo logins cannot delete data; use your own HR login for that. Set it to `false` for real use, which also switches the demo logins off.
5. Copy the `https://…onrender.com` link into the Zidio dashboard as the live demo.

Free Render services sleep when idle, so the first load can take about a minute. Open the link once before a demo or recording.

## 2. Docker on any server

```bash
cp .env.example .env   # or export the variables from README.md
docker compose up -d --build
```

Put a reverse proxy with HTTPS (Caddy, Nginx) in front and set `COOKIE_SECURE=true`. For live notifications behind Nginx add `proxy_read_timeout 3600;` and `proxy_buffering off;` for `/api/notifications/me/stream`.

## 3. Kubernetes

```bash
docker build -t your-registry/nexushr:1.0 . && docker push your-registry/nexushr:1.0
# edit the image in k8s/deployment.yaml and the host in k8s/ingress.yaml
cp k8s/secret.example.yaml k8s/secret.yaml   # fill in real values
kubectl apply -f k8s/namespace.yaml -f k8s/secret.yaml -f k8s/configmap.yaml
kubectl apply -f k8s/postgres.yaml -f k8s/redis.yaml -f k8s/deployment.yaml -f k8s/service.yaml -f k8s/hpa.yaml -f k8s/ingress.yaml
```

Login sessions live in Redis (`k8s/redis.yaml`), so people stay logged in whichever pod answers.

The deployment uses rolling updates (`maxUnavailable: 0`), readiness and liveness probes, and an HPA (2–8 pods at 70% CPU). On AWS you can run the same manifests on EKS and keep documents in the database (current design) or move them to S3.

## 4. Monitoring

```bash
docker compose --profile monitoring up -d
```

Grafana at http://localhost:3000 (admin / `GRAFANA_PASSWORD`, default `admin`) shows the NexusHR dashboard. Edit the credentials in `monitoring/prometheus.yml` to match your HR account.

## 5. Checks before you submit

- Open the live URL on a phone and a laptop; log in with all three demo accounts
- `https://your-url/actuator/health` returns `{"status":"UP"}`
- Run `loadtest/k6-smoke.js` and note the numbers for your report
- Run the ZAP scan from the GitHub Actions tab and note the result
