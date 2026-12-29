# syntax=docker/dockerfile:1.7
# Multi-stage hardened distroless build for Zensy Asistente Bolivia (Sandbox SPA + Kotlin JVM 21 Service)
# Enforces non-root 65532:65532, root-owned read-only artifacts, HTTP request/response timeouts, and <90 KB gzip UI.

FROM node:22-alpine AS ui-builder
WORKDIR /ui
COPY package.json package-lock.json tsconfig.base.json ./
COPY packages/share-qr-ui/ packages/share-qr-ui/
COPY apps/ia-bolivia-sandbox/ apps/ia-bolivia-sandbox/
RUN npm ci --ignore-scripts \
    && VITE_BOLIVIA_API_BASE="" npm run build --workspace=@zensy/ia-bolivia-sandbox

FROM eclipse-temurin:17-jdk-jammy AS jdk17

FROM eclipse-temurin:21-jdk-jammy AS jvm-builder
COPY --from=jdk17 /opt/java/openjdk /opt/jdk-17
WORKDIR /workspace
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle/ gradle/
COPY packages/ packages/
COPY services/ services/
RUN sed -i 's/\r$//' ./gradlew \
    && chmod +x ./gradlew \
    && ./gradlew -Porg.gradle.java.installations.paths=/opt/jdk-17 :services:bolivia-ai-service:installDist --no-daemon

FROM gcr.io/distroless/java21-debian12:nonroot
USER 65532:65532
WORKDIR /app

# Artifacts stay owned by root:root (0:0) so runtime nonroot UID 65532 cannot mutate code or SPA assets
COPY --from=jvm-builder /workspace/services/bolivia-ai-service/build/install/bolivia-ai-service/lib /app/lib
COPY --from=ui-builder /ui/apps/ia-bolivia-sandbox/dist /app/public

ENV BOLIVIA_BIND_HOST=0.0.0.0 \
    BOLIVIA_STATIC_DIST_DIR=/app/public \
    BOLIVIA_EPHEMERAL_DEMO_SESSIONS=false \
    BOLIVIA_REQUIRE_CORP_SSO=true \
    BOLIVIA_CORP_FIREBASE_PROJECT_ID=boc-presidencia-2611 \
    BOLIVIA_CORP_FIREBASE_AUTH_DOMAIN=boc-presidencia-2611.firebaseapp.com \
    BOLIVIA_CORP_FIREBASE_APP_ID=1:231434410910:web:7e7bc0b7aa2c875076948f \
    BOLIVIA_CORP_ALLOWED_DOMAIN=9corps.com \
    BOLIVIA_ALLOWED_HOSTS=zensy-bolivia-sandbox-694286479053.us-central1.run.app,zensy-bolivia-sandbox-fange2ym7q-uc.a.run.app \
    PORT=8080

EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-XX:+UseG1GC", "-XX:+ExitOnOutOfMemoryError", "-Dsun.net.httpserver.maxReqTime=15", "-Dsun.net.httpserver.maxRspTime=30", "-Djava.security.egd=file:/dev/./urandom", "-cp", "/app/lib/*", "com.zensy.bolivia.service.BoliviaAiHttpBridgeServerKt"]
