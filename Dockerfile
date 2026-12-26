# Multi-stage Dockerfile for Connectly (Apache Tomcat 10.1 / Jakarta EE 10)
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B clean package -DskipTests

FROM tomcat:10.1-jdk17-temurin
RUN rm -rf /usr/local/tomcat/webapps/*
COPY --from=build /app/target/connectly.war /usr/local/tomcat/webapps/ROOT.war
RUN mkdir -p /var/lib/connectly/uploads

ENV UPLOAD_DIR=/var/lib/connectly/uploads
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=20s --retries=3 \
  CMD curl -f http://localhost:8080/api/health || exit 1

CMD ["catalina.sh", "run"]
