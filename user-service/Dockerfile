FROM maven:3.9.9-eclipse-temurin-21 AS builder

WORKDIR /workspace

COPY pom.xml checkstyle.xml ./
COPY proto ./proto
COPY grpc-contract ./grpc-contract
COPY user-service/pom.xml ./user-service/pom.xml
COPY expense-service/pom.xml ./expense-service/pom.xml

RUN mvn -pl grpc-contract -am install -DskipTests -B && \
    mvn -pl user-service dependency:go-offline -B

COPY user-service/src ./user-service/src

RUN mvn -pl user-service clean package -DskipTests -B

FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup

COPY --from=builder /workspace/user-service/target/app.jar /app/app.jar
RUN chown -R appuser:appgroup /app

USER appuser

EXPOSE 8081 9090

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
