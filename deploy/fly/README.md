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
- Build context is the **repository root** for both apps

## First deploy

Run these commands from the repository root:

```sh
# 1. Create the core app (runs the Scala API)
fly apps create fathom-core --org <your-org>
fly deploy --config deploy/fly/fathom-core.toml --dockerfile deploy/images/fathom-core.Dockerfile

# 2. Create the views app (nginx + static bundle, proxies to core)
fly apps create fathom-views --org <your-org>
fly deploy --config deploy/fly/fathom-views.toml --dockerfile deploy/images/fathom-views.Dockerfile
```

After both are deployed, open `https://fathom-views.fly.dev` in a browser.

## How the proxy works

The views nginx conf template is processed at container startup:

```
FATHOM_CORE_URL=http://fathom-core.internal:8080
```

Fly.io's [private networking](https://fly.io/docs/networking/private-networking/) resolves `fathom-core.internal` to the core app within the same organization. The browser fetches `/api/snapshot`; nginx strips `/api` and forwards to `http://fathom-core.internal:8080/snapshot`.

## Redeploying after a code change

```sh
# Redeploy core (new Scala code or /snapshot fixture)
fly deploy --config deploy/fly/fathom-core.toml --dockerfile deploy/images/fathom-core.Dockerfile

# Redeploy views (new TypeScript or CSS)
fly deploy --config deploy/fly/fathom-views.toml --dockerfile deploy/images/fathom-views.Dockerfile
```

## Logs and health

```sh
fly logs --app fathom-core
fly logs --app fathom-views
fly status --app fathom-core
```

The core app exposes `GET /fingerprint` which returns the release tag and version info.
