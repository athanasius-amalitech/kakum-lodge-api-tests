# Builds the Kakum Lodge API from its own repository, unchanged, at the commit in API_REF.
FROM maven:3.9.16-eclipse-temurin-21 AS build
ARG API_REF
ADD https://github.com/athanasius-amalitech/spring-web-c-kakum-lodge.git#${API_REF} /api
WORKDIR /api
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre
COPY --from=build /api/target/cabins-api-*.jar /api.jar
USER nobody
EXPOSE 8080
HEALTHCHECK --interval=2s --timeout=3s --start-period=30s --retries=30 \
    CMD curl -fs http://localhost:8080/v3/api-docs -o /dev/null
ENTRYPOINT ["java", "-jar", "/api.jar"]
