ARG MAVEN_VERSION=3.9.16
ARG JAVA_VERSION=25

FROM docker.io/library/maven:${MAVEN_VERSION}-eclipse-temurin-${JAVA_VERSION}

RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        git \
        curl \
        vim \
        libasound2t64 \
        libgl1 \
        libgtk-3-0 \
        libx11-6 \
        libxext6 \
        libxi6 \
        libxrandr2 \
        libxrender1 \
        libxtst6 \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /workspace
