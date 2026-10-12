ARG MAVEN_VERSION=3.9.16
ARG JAVA_VERSION=25

FROM docker.io/library/maven:${MAVEN_VERSION}-eclipse-temurin-${JAVA_VERSION}

RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        git \
        curl \
        vim \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /workspace
