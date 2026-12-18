FROM eclipse-temurin:25-jre-alpine@sha256:69c2a26e9894016e274c880fa542956d005b3755f84db765145185e87405bd89

# Unprivileged user; the database connection comes from the environment.
RUN addgroup -S wakey \
    && adduser -S -G wakey wakey \
    && mkdir -p /app \
    && chown -R wakey:wakey /app

WORKDIR /app
COPY --chown=wakey:wakey dist/*.jar /app/wakey-server.jar

USER wakey
# Production logs: one JSON line per entry in the Elastic Common Schema format.
ENV LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs
EXPOSE 8080
HEALTHCHECK --interval=30s --start-period=45s --start-interval=3s --timeout=4s --retries=3 \
    CMD ["wget", "-q", "-T", "3", "-O", "/dev/null", "http://127.0.0.1:8080/healthz"]
ENTRYPOINT ["java", "-jar", "/app/wakey-server.jar"]
