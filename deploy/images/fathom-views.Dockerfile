# fathom-views — static HTML/JS bundle served by nginx
# Build context: repo root
# Pin base digests before production:
#   docker pull --platform linux/amd64 node:22-alpine
#   docker pull --platform linux/amd64 nginx:1.27-alpine
# append @sha256:<digest> to each FROM line.

# ── Build stage ───────────────────────────────────────────────────────────────
FROM node:22-alpine AS build

RUN npm install -g pnpm@12.29.0 --no-fund --no-audit

WORKDIR /build

# Layer 1: install dependencies (cached across source changes)
# pnpm 10+ blocks install scripts by default; --ignore-scripts installs all
# packages first, then approve-builds esbuild runs only its postinstall.
COPY views/package.json views/pnpm-lock.yaml views/pnpm-workspace.yaml ./
RUN pnpm install --frozen-lockfile --ignore-scripts && pnpm approve-builds esbuild

# Layer 2: source
COPY views/ .
RUN pnpm build

# ── Runtime stage ─────────────────────────────────────────────────────────────
FROM nginx:1.27-alpine AS runtime

# Apply OS security patches
RUN apk upgrade --no-cache

LABEL org.opencontainers.image.title="fathom-views" \
      org.opencontainers.image.description="Fathom views: possibility map, option screen, trigger cards, research menu" \
      org.opencontainers.image.licenses="proprietary"

COPY --from=build /build/dist/ /usr/share/nginx/html/
# Template is processed at container start via nginx built-in envsubst.
# NGINX_ENVSUBST_TEMPLATE_VARS=FATHOM_CORE_URL limits substitution to that var.
COPY deploy/images/nginx.conf.template /etc/nginx/templates/default.conf.template

EXPOSE 80

HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
    CMD wget -qO- http://localhost/ > /dev/null 2>&1 || exit 1
