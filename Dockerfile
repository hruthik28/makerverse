FROM node:26-alpine@sha256:5f34ae846dc28d3666d2929d94301a3cf79ca946c36f467525ee869dfb171e33 AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
ARG MAKERVERSE_GUEST_UI_ENABLED=false
ARG MAKERVERSE_PERSISTENT_ACCEPTANCE_UI=false
ARG MAKERVERSE_PRODUCTION_STUDIOS_UI=false
RUN npm run build

FROM maven:3.9-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320 AS maven-tools
ADD --checksum=sha256:b530942257fb935f8b2cfaa5f8eb5bd59c555fd8e8d01b8ce98912e077ea606c https://repo.maven.apache.org/maven2/com/google/guava/guava/33.7.2-jre/guava-33.7.2-jre.jar /tmp/guava-33.7.2-jre.jar
RUN test -f /usr/share/maven/lib/guava-33.6.0-jre.jar \
    && rm /usr/share/maven/lib/guava-33.6.0-jre.jar \
    && mv /tmp/guava-33.7.2-jre.jar /usr/share/maven/lib/guava-33.7.2-jre.jar

FROM eclipse-temurin:21.0.13.1_2-jdk-jammy@sha256:22f88be5b263ffcbe2e2d70eeea13478a6010736146194f0bfb7f68d91d5bbf1 AS build
COPY --from=maven-tools /usr/share/maven /usr/share/maven
ENV PATH="/usr/share/maven/bin:${PATH}"
WORKDIR /workspace
COPY backend/pom.xml .
COPY backend/src/main src/main
COPY --from=web /web/dist/ src/main/resources/static/
RUN mvn -B -C -Dmaven.test.skip=true package

FROM eclipse-temurin:21.0.13.1_2-jre-jammy@sha256:c49679030e6d840bd2ec87f6f0fe4bef44f788db4b80128c2b09f71563aa1a7f AS runtime
USER root
RUN apt-get update \
    && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
       curl libcurl4 wget perl-base dpkg \
    && dpkg --compare-versions "$(dpkg-query -W -f='${Version}' curl)" ge 7.81.0-1ubuntu1.32 \
    && dpkg --compare-versions "$(dpkg-query -W -f='${Version}' libcurl4)" ge 7.81.0-1ubuntu1.32 \
    && dpkg --compare-versions "$(dpkg-query -W -f='${Version}' wget)" ge 1.21.2-2ubuntu1.6 \
    && dpkg --compare-versions "$(dpkg-query -W -f='${Version}' perl-base)" ge 5.34.0-3ubuntu1.13 \
    && dpkg --compare-versions "$(dpkg-query -W -f='${Version}' dpkg)" ge 1.21.1ubuntu2.7 \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build --chmod=0444 /workspace/target/makerverse-app-0.1.0-SNAPSHOT.jar app.jar
USER 10001:10001
ENV SPRING_PROFILES_ACTIVE=production
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD curl --fail --silent --max-time 3 http://127.0.0.1:${PORT:-8080}/api/v1/health/ready > /dev/null || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "/app/app.jar"]
