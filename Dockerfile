# Estágio 1: build
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# As dependências ficam em uma camada própria, reaproveitada enquanto o pom não muda.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src src
RUN mvn -B -q package -DskipTests

# Estágio 2: execução
FROM eclipse-temurin:21-jre
WORKDIR /app

RUN useradd --system --no-create-home --shell /usr/sbin/nologin app
COPY --from=build /app/target/armazenagem.jar app.jar

USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
