FROM maven:3.10.2-eclipse-temurin-21-alpine AS build
WORKDIR /build

COPY pom.xml ./
COPY src/ src/

RUN mvn -B -ntp clean verify

FROM eclipse-temurin:21-jre-alpine

COPY --from=build /build/target/*.jar /app.jar

USER 10001:10001

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app.jar"]
