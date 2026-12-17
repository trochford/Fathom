# fathom-adapter — Python extract-to-core pipeline
# Build context: repo root
# Pin base digest before production:
#   docker pull --platform linux/amd64 python:3.12-slim
# append @sha256:<digest> to the FROM line.

FROM python:3.12-slim

LABEL org.opencontainers.image.title="fathom-adapter" \
      org.opencontainers.image.description="Fathom adapter: delivery → core tables (C3, C6, C7)" \
      org.opencontainers.image.licenses="proprietary"

# Apply OS security patches before installing anything else
RUN apt-get update && apt-get upgrade -y --no-install-recommends && rm -rf /var/lib/apt/lists/*

# Install uv — pin version to match adapter/uv.lock toolchain
COPY --from=ghcr.io/astral-sh/uv:0.13.16 /uv /usr/local/bin/uv

RUN groupadd --gid 1001 fathom && \
    useradd --uid 1001 --gid fathom --shell /sbin/nologin --no-create-home fathom && \
    mkdir -p /app /delivery /output && \
    chown fathom:fathom /app /delivery /output

WORKDIR /app

# Layer 1: dependencies (cached across source changes)
COPY --chown=fathom:fathom adapter/pyproject.toml adapter/uv.lock ./

# Layer 2: source and crosswalks
COPY --chown=fathom:fathom adapter/src/   src/
COPY --chown=fathom:fathom adapter/crosswalks/ crosswalks/

RUN uv sync --no-dev --frozen

USER fathom

# Mount delivery at /delivery (read-only) and output at /output.
# Example: docker run --rm \
#   -v /path/to/delivery:/delivery:ro \
#   -v /path/to/output:/output \
#   -e FATHOM_API_URL=http://core:8080 \
#   fathom-adapter run /delivery /output
VOLUME ["/delivery", "/output"]

ENTRYPOINT ["uv", "run", "fathom-adapter"]
CMD ["--help"]
