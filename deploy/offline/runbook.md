# Fathom Demonstrator — Offline Runbook

Minimum steps to run the demonstrator from built images, without network access.
All commands run from the repo root unless otherwise noted.

---

## Prerequisites

| Tool | Minimum version |
|------|----------------|
| Docker | 25.0 |
| Docker Compose (plugin) | 2.24 |

---

## First-time setup

### 1 — Create the DB password secret

```sh
mkdir -p secrets
printf 'changeme' > secrets/db_password.txt
chmod 600 secrets/db_password.txt
```

Replace `changeme` with a strong password before any multi-user deployment.

### 2 — Pin base image digests (recommended before production)

For each Dockerfile in `deploy/images/`, pull the base image, record its digest,
and append `@sha256:<digest>` to the matching `FROM` line:

```sh
docker pull --platform linux/amd64 eclipse-temurin:17-jdk-jammy
docker pull --platform linux/amd64 eclipse-temurin:17-jre-jammy
docker pull --platform linux/amd64 python:3.12-slim
docker pull --platform linux/amd64 node:22-alpine
docker pull --platform linux/amd64 nginx:1.27-alpine
docker pull --platform linux/amd64 postgres:16-alpine
# docker inspect --format='{{index .RepoDigests 0}}' <image>
```

---

## Build images

```sh
# Use plain `docker build` if `docker buildx` reports "default endpoint not found":
docker build -f deploy/images/fathom-core.Dockerfile    -t fathom-core:latest    .
docker build -f deploy/images/fathom-adapter.Dockerfile -t fathom-adapter:latest .
docker build -f deploy/images/fathom-views.Dockerfile   -t fathom-views:latest   .
```

If `docker buildx` is available:

```sh
docker buildx build -f deploy/images/fathom-core.Dockerfile    -t fathom-core:latest    .
docker buildx build -f deploy/images/fathom-adapter.Dockerfile -t fathom-adapter:latest .
docker buildx build -f deploy/images/fathom-views.Dockerfile   -t fathom-views:latest   .
```

### Generate SBOM (optional)

```sh
# Requires docker buildx with the sbom provenance driver (Docker Desktop 4.11+)
docker buildx build --sbom=true --provenance=true \
    -f deploy/images/fathom-core.Dockerfile -t fathom-core:latest .
```

### Vulnerability scan (optional)

```sh
# Requires trivy: https://trivy.dev
trivy image --exit-code 1 --severity HIGH,CRITICAL fathom-core:latest
trivy image --exit-code 1 --severity HIGH,CRITICAL fathom-adapter:latest
trivy image --exit-code 1 --severity HIGH,CRITICAL fathom-views:latest
```

---

## Start the stack

```sh
cd deploy/compose
docker compose up -d
```

Wait for `core` to report healthy (≈30 s):

```sh
docker compose ps
```

---

## Run the adapter

Ingest the practice fixture delivery into the core:

```sh
# From deploy/compose/
docker compose --profile run run --rm adapter \
    run /fathom/delivery /fathom/output \
    --crosswalk-dir crosswalks/mn-dhs \
    --api-url http://core:8080
```

The adapter reads from `fixtures/syn-state/delivery-01/` (mounted read-only at
`/fathom/delivery`) and writes core tables to `./output/` on the host.

**Note on volume permissions:** if the `output/` directory on the host was created by
Docker as root (common on WSL2), add `--user root` to the command:

```sh
docker compose --profile run run --rm --user root adapter \
    run /fathom/delivery /fathom/output \
    --crosswalk-dir crosswalks/mn-dhs \
    --api-url http://core:8080
```

To ingest a different delivery:

```sh
DELIVERY_DIR=/path/to/delivery OUTPUT_DIR=/path/to/output \
    docker compose --profile run run --rm adapter \
    run /fathom/delivery /fathom/output \
    --crosswalk-dir crosswalks/mn-dhs \
    --api-url http://core:8080
```

---

## Access the views

Open <http://localhost:3000> in a browser.

The core API is available at <http://localhost:8080> (useful for debugging with
`curl localhost:8080/fingerprint`).

---

## Stop the stack

```sh
cd deploy/compose
docker compose down
```

To also remove the database volume (destroys all ingested data):

```sh
docker compose down -v
```

---

## Sign images (optional — requires cosign)

```sh
# Install cosign: https://docs.sigstore.dev/cosign/system_config/installation/
cosign sign fathom-core:latest
cosign sign fathom-adapter:latest
cosign sign fathom-views:latest
```

---

## Troubleshooting

| Symptom | Check |
|---------|-------|
| `core` never healthy | `docker compose logs core` — look for DB connection error |
| `views` returns 502 | core not yet healthy; wait and reload |
| Adapter exits 1 | `docker compose logs adapter` — check manifest checksum |
| `internal: true` network — no internet from containers | Expected. Containers make no outbound calls by design |
