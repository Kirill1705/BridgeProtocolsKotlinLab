FROM public.ecr.aws/docker/library/eclipse-temurin:25-jdk AS builder
WORKDIR /workspace
COPY gradlew build.gradle.kts settings.gradle.kts .editorconfig ./
COPY gradle/ gradle/
COPY protocol-service/build.gradle.kts protocol-service/
COPY minimax-contracts/build.gradle.kts minimax-contracts/
COPY minimax-service/build.gradle.kts minimax-service/
COPY minimax-contracts/src/main/ minimax-contracts/src/main/
COPY protocol-service/src/main/ protocol-service/src/main/
RUN --mount=type=cache,target=/root/.gradle,sharing=locked ./gradlew --no-daemon --max-workers=4 :protocol-service:bootJar

FROM public.ecr.aws/docker/library/eclipse-temurin:25-jre
WORKDIR /app
COPY --from=builder /workspace/protocol-service/build/libs/app.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
