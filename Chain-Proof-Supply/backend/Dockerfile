FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /workspace
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S chainproof && adduser -S chainproof -G chainproof
COPY --from=build /workspace/target/chainproof-backend.jar /app/app.jar
USER chainproof
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
