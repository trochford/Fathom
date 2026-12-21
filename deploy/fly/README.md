# Fly.io deployment

The demonstrator runs as two Fly.io apps in the same organization:

| App | Image | Purpose |
|-----|-------|---------|
| `fathom-core` | `fathom-core.Dockerfile` | Scala API serving `/snapshot`, `/validate`, `/fingerprint` |
| `fathom-views` | `fathom-views.Dockerfile` | nginx serving the static view bundle; proxies `/api/` to core |

Both apps use `auto_stop_machines = true` so they scale to zero when idle (~$0 at rest, ~$5–15/month under light use).

## Prerequisites

- [flyctl](https://fly.io/docs/flyctl/install/) installed and authenticated (`fly auth login`)
- An organization with two app names available: `fathom-core` and `fathom-views`
- All commands run from the **repository root** (the build context must be the repo root so `COPY fixtures/syn-state/` and `COPY views/` resolve correctly)

## First deploy

```sh
# 1. Create the apps
fly apps create fathom-core
fly apps create fathom-views

# 2. Deploy core (Scala API + baked-in fixtures)
fly deploy \
  --config deploy/fly/fathom-core.toml \
  --dockerfile deploy/images/fathom-core.Dockerfile

# 3. Deploy views (nginx static bundle, proxies /api/ to core)
fly deploy \
  --config deploy/fly/fathom-views.toml \
  --dockerfile deploy/images/fathom-views.Dockerfile
```

After both are deployed, open `https://fathom-views.fly.dev` in a browser.

## How the proxy works

The nginx template is processed at container startup with:

```
FATHOM_CORE_URL=http://fathom-core.internal:8080
```

Fly.io's [private networking](https://fly.io/docs/networking/private-networking/) resolves `fathom-core.internal` to the core app within the same organization. The browser fetches `/api/snapshot`; nginx strips `/api` and forwards to `http://fathom-core.internal:8080/snapshot`.

The core app is also publicly reachable at `https://fathom-core.fly.dev` (useful for curl debugging).

## Redeploying after a code change

```sh
# Redeploy core (Scala code, fixture, or Dockerfile change)
fly deploy \
  --config deploy/fly/fathom-core.toml \
  --dockerfile deploy/images/fathom-core.Dockerfile

# Redeploy views (TypeScript, CSS, or nginx template change)
fly deploy \
  --config deploy/fly/fathom-views.toml \
  --dockerfile deploy/images/fathom-views.Dockerfile
```

## Logs and health

```sh
fly logs --app fathom-core
fly logs --app fathom-views
fly status --app fathom-core
fly status --app fathom-views
```

The core exposes `GET /fingerprint` which returns the release tag and version info:

```sh
curl https://fathom-core.fly.dev/fingerprint
```

## App name conflicts

Fly.io app names are globally unique. If `fathom-core` or `fathom-views` are taken,
choose alternatives (e.g. `fathom-demo-core`) and update the `app =` line in each
`.toml` and `FATHOM_CORE_URL` in `fathom-views.toml`.
