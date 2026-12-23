# The test suite. Needs a running API: set API_BASE_URI, or use compose.yaml to start both.
FROM maven:3.9.16-eclipse-temurin-21
WORKDIR /suite

# Download dependencies and Allure once, so a change to a test does not download them again.
COPY pom.xml .
RUN mvn -B -q verify -DskipTests

COPY src src
COPY docker/run-suite.sh /usr/local/bin/run-suite
RUN chmod +x /usr/local/bin/run-suite && mvn -B -q test-compile

ENV API_BASE_URI=http://localhost:8080
CMD ["run-suite"]
