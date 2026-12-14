# stage 1
FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /app

COPY backend/ backend/

RUN mvn -B -f backend/pom.xml -pl notification-service -am package
RUN mkdir /app/data

# stage 2
FROM gcr.io/distroless/java21-debian13:nonroot

WORKDIR /app

COPY --from=builder /app/backend/notification-service/target/notification-service-0.1.0.jar ./app.jar
COPY --from=builder --chown=65532:65532 /app/data ./data

EXPOSE 8080

USER 65532:65532

CMD ["app.jar"]
