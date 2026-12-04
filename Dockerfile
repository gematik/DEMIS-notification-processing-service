# Declare Source Digest for the Base Image
ARG SOURCE_DIGEST=sha256:7ea25bee8803671c7d3532c3111c7452c0291c751c3488e057d76066e6a7104c

###########################################################################
# Stage 1: Extract Spring Boot JAR
###########################################################################

# When updating the image, do not forget to update the line in Stage 2 aswell!
FROM gematik1/osadl-alpine-openjdk25-jre:1.1.4@${SOURCE_DIGEST}  AS extractor

USER root
WORKDIR /builder

COPY ./target/notification-processing-service.jar application.jar

RUN java -Djarmode=tools \
         -jar application.jar \
         extract \
         --destination /extracted \
         --application-filename notification-processing-service.jar

###########################################################################
# Stage 2: Runtime Image and AOT Training
###########################################################################
FROM gematik1/osadl-alpine-openjdk25-jre:1.1.4@${SOURCE_DIGEST}

# Redeclare Source Digest to be used in the build context
# https://docs.docker.com/engine/reference/builder/#understand-how-arg-and-from-interact
ARG SOURCE_DIGEST

USER root

# The STOPSIGNAL instruction sets the system call signal that will be sent to the container to exit
# SIGTERM = 15 - https://de.wikipedia.org/wiki/Signal_(Unix)
STOPSIGNAL SIGTERM

# Define the exposed port or range of ports for the service
EXPOSE 8080

# Defining Healthcheck
HEALTHCHECK --interval=15s \
            --timeout=10s \
            --start-period=30s \
            --retries=3 \
            CMD ["/usr/bin/wget", "--no-verbose", "--tries=1", "--spider", "http://localhost:8080/actuator/health"]

# Default USERID and GROUPID
ARG USERID=10000
ARG GROUPID=10000

RUN mkdir -p /opt/aot \
    && chown "$USERID:$GROUPID" /opt/aot

COPY --from=extractor \
     --chown=$USERID:$GROUPID \
     /extracted/ /opt/app/

# Run as User (not root)
USER $USERID:$GROUPID

# Train with the same JVM, user, application files and paths as at runtime.
RUN java \
      -XX:AOTCacheOutput=/opt/aot/app.aot \
      -Dspring.context.exit=onRefresh \
      -jar /opt/app/notification-processing-service.jar \
    && test -s /opt/aot/app.aot

ENTRYPOINT ["java", "-XX:AOTCache=/opt/aot/app.aot", "-jar", "/opt/app/notification-processing-service.jar"]

# Git Args
ARG COMMIT_HASH
ARG VERSION

###########################
# Labels
###########################
LABEL de.gematik.vendor="gematik GmbH" \
      maintainer="software-development@gematik.de" \
      de.gematik.app="DEMIS Notification Processing Service" \
      de.gematik.git-repo-name="https://gitlab.prod.ccs.gematik.solutions/demis/services/notification-processing-service.git" \
      de.gematik.commit-sha=$COMMIT_HASH \
      de.gematik.version=$VERSION \
      de.gematik.source.digest=$SOURCE_DIGEST
