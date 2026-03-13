# ── Dockerfile for ALL Spring Boot services ──────────────────────────────
# Used by docker-compose with build args per service.
# Build the JAR first with: mvn clean package -pl <module> -am -DskipTests
# ──────────────────────────────────────────────────────────────────────────

FROM eclipse-temurin:21-jre-alpine

RUN addgroup -S appgroup && adduser -S appuser -G appgroup

WORKDIR /app

ARG JAR_FILE
COPY target/${JAR_FILE} app.jar

RUN chown appuser:appgroup app.jar

USER appuser

# JVM tuning for containers:
#  -XX:MaxRAMPercentage=75   — let the JVM use up to 75% of container RAM
#  -XX:+UseG1GC              — G1 is optimal for microservices (low pause time)
#  -Djava.security.egd       — faster SecureRandom for Tomcat
ENTRYPOINT ["java", \
  "-XX:MaxRAMPercentage=75.0", \
  "-XX:+UseG1GC", \
  "-XX:+UseContainerSupport", \
  "-Djava.security.egd=file:/dev/./urandom", \
  "-jar", "app.jar"]
