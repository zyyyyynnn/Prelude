FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /app
COPY backend/pom.xml .
RUN mvn dependency:go-offline -B
COPY backend/src ./src
RUN mvn package -Dmaven.test.skip=true -B --no-transfer-progress

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN export DEBIAN_FRONTEND=noninteractive \
    && apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && apt-get install -y --no-install-recommends --only-upgrade \
       libc6 libc-bin locales libc-gconv-modules-extra \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 10001 --home /app prelude
COPY --from=build /app/target/prelude-backend-1.0.0.jar app.jar
COPY --from=build /app/src/main/resources/licenses /app/licenses
COPY LICENSE /app/licenses/LICENSE
USER prelude
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=45s --retries=12 \
  CMD curl -fsS http://127.0.0.1:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
