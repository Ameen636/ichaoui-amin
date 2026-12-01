# Runtime image for the Spring Boot backend.
# The Jenkins Package stage creates target/backend-1.0.0.jar before this build.
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

COPY target/backend-1.0.0.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
