FROM maven:3.9.11-eclipse-temurin-21@sha256:6fdc855a6ed81d288ca7ca37ac6ff5e9308b612485c0801d70b25a858c83d237 AS build
WORKDIR /app
COPY backend/pom.xml .
RUN mvn dependency:go-offline -B
COPY backend/src ./src
RUN mvn package -Dmaven.test.skip=true -B --no-transfer-progress

FROM eclipse-temurin:21-jre@sha256:29a28010cbba870b62ada5c495c258393aef8476c9ba886059de4901024bbd6b
WORKDIR /app
RUN export DEBIAN_FRONTEND=noninteractive \
    && apt-get update \
    && apt-get install -y --no-install-recommends \
       libc6=2.43-2ubuntu2.8 libc-bin=2.43-2ubuntu2.8 \
       libc-gconv-modules-extra=2.43-2ubuntu2.8 locales=2.43-2ubuntu2.8 \
       login.defs=1:4.17.4-2ubuntu3.2 passwd=1:4.17.4-2ubuntu3.2 \
    && rm -rf /var/lib/apt/lists/* \
    && rm -f /usr/bin/pebble \
    && useradd --system --uid 10001 --home /app prelude
COPY --from=build /app/target/prelude-backend-1.0.0.jar app.jar
COPY --from=build /app/src/main/resources/licenses /app/licenses
COPY LICENSE /app/licenses/LICENSE
USER prelude
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=45s --retries=12 \
  CMD curl -fsS http://127.0.0.1:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
