# syntax=docker/dockerfile:1
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml ./
COPY src ./src
# Keep test/build tooling out of the final image. Normal tests run during the build.
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp verify

FROM eclipse-temurin:21-jre-jammy AS runtime
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --gid 10001 library \
    && useradd --uid 10001 --gid library --no-create-home --home-dir /app --shell /usr/sbin/nologin library \
    && mkdir -p /app/uploads/authors \
    && chown -R library:library /app
WORKDIR /app
COPY --from=build --chown=library:library /workspace/target/*.jar /app/app.jar
ENV SERVER_ADDRESS=0.0.0.0 \
    LIBRARY_UPLOAD_DIRECTORY=/app/uploads \
    LIBRARY_AUTHOR_PHOTO_DIRECTORY=/app/uploads/authors \
    JAVA_TOOL_OPTIONS=-Djava.awt.headless=true
USER 10001:10001
EXPOSE 8085
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
