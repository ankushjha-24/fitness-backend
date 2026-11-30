FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY . .
RUN chmod +x mvnw && ./mvnw -B package

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 --create-home spring
COPY --from=build --chown=10001:10001 /workspace/target/*.jar /app/app.jar
USER 10001
EXPOSE 8888
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
