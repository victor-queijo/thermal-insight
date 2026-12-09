# Stage 1: Build com Maven e Java 21
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /app

# Baixa dependencias primeiro para aproveitar cache de camadas
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copia codigo-fonte e empacota o JAR
COPY src ./src
RUN mvn clean package -DskipTests -B

# Stage 2: Runtime leve com JRE 21
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup

COPY --from=builder /app/target/thermal-insight.jar app.jar
RUN mkdir -p /app/data && chown -R appuser:appgroup /app

USER appuser

ENV PORT=8000
EXPOSE 8000

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
