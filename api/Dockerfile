# ---- build ------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

# ---- runtime ----------------------------------------------------------------
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /app/target/pautas-api.jar app.jar
USER app

# Ajustada para o plano grátis do Render (512 MB, CPU fracionada):
# heap proporcional ao container, GC serial (menos threads), compilação C1 (sobe mais rápido) e
# 4 threads para as virtual threads (o container enxerga 1 CPU; assim uma espera longa não trava as outras).
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k -XX:+ExitOnOutOfMemoryError -Djdk.virtualThreadScheduler.parallelism=4"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
