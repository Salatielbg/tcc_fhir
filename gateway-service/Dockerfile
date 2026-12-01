# ==============================================================================
# Estágio 1: Build da Aplicação (Maven + Temurin 17 Alpine)
# ==============================================================================
FROM maven:3.9.6-eclipse-temurin-17-alpine AS builder
WORKDIR /app

# Cache de dependências baseado no pom.xml
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Compilação e empacotamento do artefato
COPY src ./src
RUN mvn clean package -DskipTests -B

# ==============================================================================
# Estágio 2: Runtime Otimizado (Temurin 17 JRE Alpine)
# ==============================================================================
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Execução segura com usuário não-root
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser:appgroup

COPY --from=builder /app/target/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
