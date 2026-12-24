# The test suite. Needs a running API: set API_BASE_URI, or use compose.yaml to start both.
FROM maven:3.9.16-eclipse-temurin-21
WORKDIR /suite

# Download dependencies and Allure once, so a change to a test does not download them again.
COPY pom.xml .
RUN mvn -B -q verify -DskipTests

COPY src src
COPY docker/run-suite.sh /usr/local/bin/run-suite
# Compiles the tests and runs the contract checker's own checks. The API tests wait for an API.
RUN chmod +x /usr/local/bin/run-suite && mvn -B -q verify -DskipITs && rm -rf target/allure-results

ENV API_BASE_URI=http://localhost:8080
ENV API_TIMEOUT_SECONDS=30
CMD ["run-suite"]
