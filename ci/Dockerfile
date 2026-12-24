FROM docker:cli AS client
FROM maven:3.9-eclipse-temurin-17 AS build
FROM jenkins/inbound-agent:jdk21
COPY --from=client /usr/local/bin/docker /usr/local/bin/docker
COPY --from=client /usr/local/libexec/docker/cli-plugins/docker-buildx /usr/local/libexec/docker/cli-plugins/docker-buildx
COPY --from=build /opt/java/openjdk /opt/jdk17
COPY --from=build /usr/share/maven /opt/maven
ENV PATH="/opt/maven/bin:${PATH}"
RUN git --version && JAVA_HOME=/opt/jdk17 mvn -v && docker buildx version
