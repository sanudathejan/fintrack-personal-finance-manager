FROM eclipse-temurin:21-jdk-noble@sha256:a14f6874e06bff96fbb3eba067a30fdb3581cf6ec59e1666b0e32b8635242138 AS build
WORKDIR /build
RUN sed -i 's|http://|https://|g' /etc/apt/sources.list.d/ubuntu.sources \
    && apt-get update \
    && apt-get install -y --no-install-recommends unzip \
    && rm -rf /var/lib/apt/lists/*
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN sed -i 's/\r$//' mvnw && chmod u+x mvnw
COPY src/main/ src/main/
RUN --mount=type=cache,target=/root/.m2 ./mvnw --batch-mode --no-transfer-progress --ignore-transitive-repositories -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre-noble@sha256:db4cf61361c5cea7f09b6bbfecfc909f5be488e00f8fb03a17c4426df1e05a25
LABEL org.opencontainers.image.title="FinTrack Backend"
WORKDIR /app
RUN groupadd --gid 10001 fintrack \
    && useradd --uid 10001 --gid fintrack --no-create-home --shell /usr/sbin/nologin fintrack
COPY --from=build --chown=10001:10001 /build/target/fintrack.jar ./fintrack.jar
COPY --chmod=0555 docker-healthcheck.sh /usr/local/bin/fintrack-healthcheck
USER 10001:10001
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=4s --start-period=45s --retries=6 CMD ["bash", "/usr/local/bin/fintrack-healthcheck"]
ENTRYPOINT ["java", "-jar", "/app/fintrack.jar"]
