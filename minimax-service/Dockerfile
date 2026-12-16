FROM public.ecr.aws/docker/library/eclipse-temurin:25-jdk AS builder
WORKDIR /workspace
COPY gradlew build.gradle.kts settings.gradle.kts .editorconfig ./
COPY gradle/ gradle/
COPY protocol-service/build.gradle.kts protocol-service/
COPY minimax-contracts/build.gradle.kts minimax-contracts/
COPY minimax-service/build.gradle.kts minimax-service/
COPY minimax-contracts/src/main/ minimax-contracts/src/main/
COPY minimax-service/src/main/ minimax-service/src/main/
COPY minimax-service/third-party/dds/ minimax-service/third-party/dds/
RUN --mount=type=cache,target=/root/.gradle,sharing=locked ./gradlew --no-daemon --max-workers=4 :minimax-service:bootJar

FROM public.ecr.aws/docker/library/eclipse-temurin:25-jre
WORKDIR /app
COPY --from=builder /workspace/minimax-service/build/libs/minimax.jar app.jar
EXPOSE 9090
ENTRYPOINT ["java", "--enable-native-access=ALL-UNNAMED", "-jar", "app.jar"]
