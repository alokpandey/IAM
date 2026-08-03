# multi-stage dockerfile for iam service

# stage 1: build
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# copy all source code
COPY pom.xml .
COPY shared-libraries/ shared-libraries/
COPY src/ src/

# build shared libraries first (they need to be in local maven repo)
RUN cd shared-libraries/iam-common-dtos && mvn clean install -DskipTests
RUN cd shared-libraries/iam-graph-sdk-wrapper && mvn clean install -DskipTests
RUN cd shared-libraries/iam-security-starter && mvn clean install -DskipTests

# build main application
RUN mvn clean package -DskipTests

# stage 2: runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# create non-root user
RUN addgroup -S -g 1000 spring && adduser -S -u 1000 -G spring spring

# download application insights java agent (production-recommended approach)
ARG APPINSIGHTS_AGENT_VERSION=3.5.4
ADD --chown=spring:spring https://github.com/microsoft/ApplicationInsights-Java/releases/download/${APPINSIGHTS_AGENT_VERSION}/applicationinsights-agent-${APPINSIGHTS_AGENT_VERSION}.jar applicationinsights-agent.jar

USER spring:spring

# copy jar and config from build stage
COPY --from=build /app/target/iam-*.jar app.jar
COPY --from=build --chown=spring:spring /app/src/main/resources/applicationinsights.json applicationinsights.json

# expose port
EXPOSE 8080

# health check
HEALTHCHECK --interval=30s --timeout=3s --start-period=60s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider http://localhost:8080/api/actuator/health || exit 1

# run application with app insights agent
ENTRYPOINT ["java", \
  "-javaagent:/app/applicationinsights-agent.jar", \
  "-XX:+UseContainerSupport", \
  "-XX:MaxRAMPercentage=75.0", \
  "-Djava.security.egd=file:/dev/./urandom", \
  "-jar", \
  "app.jar"]

