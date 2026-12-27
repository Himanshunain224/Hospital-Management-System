FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /build
COPY . .
RUN sh mvnw -B -ntp clean verify

FROM eclipse-temurin:21-jre-alpine
COPY --from=build /build/target/*.jar /app.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app.jar"]
