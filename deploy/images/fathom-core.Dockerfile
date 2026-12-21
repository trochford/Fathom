# fathom-core — JVM API server
# Build context: repo root
# Pin base digests before production:
#   docker pull --platform linux/amd64 eclipse-temurin:17-jdk-jammy
#   docker pull --platform linux/amd64 eclipse-temurin:17-jre-jammy
# append @sha256:<digest> to each FROM line.

# ── Build stage ───────────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jdk-jammy AS build

ARG SBT_VERSION=1.10.1
RUN apt-get update && apt-get install -y --no-install-recommends curl ca-certificates && \
    curl -fsSL "https://github.com/sbt/sbt/releases/download/v${SBT_VERSION}/sbt-${SBT_VERSION}.tgz" \
    | tar xz -C /usr/local && \
    rm -rf /var/lib/apt/lists/*
ENV PATH="/usr/local/sbt/bin:${PATH}"

WORKDIR /build

# Layer 1: sbt metadata (cached across source changes)
COPY core/project/ project/
COPY core/build.sbt .
RUN sbt update

# Layer 2: source
COPY core/ .
RUN sbt api/assembly

# ── Runtime stage ─────────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jre-jammy AS runtime

LABEL org.opencontainers.image.title="fathom-core" \
      org.opencontainers.image.description="Fathom core engine and HTTP API (C0a)" \
      org.opencontainers.image.licenses="proprietary"

RUN groupadd --gid 1001 fathom && \
    useradd --uid 1001 --gid fathom --shell /sbin/nologin --no-create-home fathom

COPY --from=build --chown=fathom:fathom \
    /build/api/target/scala-3.3.3/fathom-core.jar /app/fathom-core.jar

# Bake synthetic fixtures into the image so /snapshot works without a volume mount.
# These are small synthetic files; no real data (DR-7, rule 2 in CLAUDE.md).
COPY --chown=fathom:fathom fixtures/syn-state/ /fathom/fixtures/

USER fathom
WORKDIR /app
EXPOSE 8080

ENV FATHOM_PORT=8080 \
    FATHOM_MANIFEST_VERSION=unset \
    FATHOM_DATA_VERSION=unset \
    FATHOM_MANIFEST_PATH=/fathom/fixtures/manifest-demo.yaml

HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=3 \
    CMD wget -qO- "http://localhost:${FATHOM_PORT}/fingerprint" > /dev/null 2>&1 || exit 1

ENTRYPOINT ["java", \
    "-XX:+UseContainerSupport", \
    "-XX:MaxRAMPercentage=75.0", \
    "-jar", "/app/fathom-core.jar"]
