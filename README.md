# Kakum Lodge API tests

An automated test suite for the
[Kakum Lodge booking API](https://github.com/athanasius-amalitech/spring-web-c-kakum-lodge). It
runs on every push and fails if a booking can be duplicated, an overlap can slip through, or an
endpoint stops keeping its contract. It tests the API from the outside and never changes its code.

- [Test strategy](docs/TEST-STRATEGY.md): what is tested, with which tools, and every scenario.
- [Test note and rationale](docs/TEST-NOTE.md): results, bugs found in the API, and design choices.
- [Sample Allure report](docs/sample-report/allure-report.html): download it and open it in a browser.
- [Postman collection](postman/kakum-lodge.postman_collection.json): the same endpoints by hand.

![Allure report overview, every test passing](docs/sample-report/overview.png)

## How it works

```mermaid
flowchart LR
  A["Push"] --> B["Build API at pinned commit"]
  B --> C["Run the suite"]
  C --> D["Publish Allure report"]
  D --> E{"All passed?"}
  E -- yes --> F["Build passes"]:::good
  E -- no --> G["Build fails"]:::bad
  classDef bad fill:#ffebe9,stroke:#cf222e,color:#24292f
  classDef good fill:#dafbe1,stroke:#1a7f37,color:#24292f
```

## Running it

**With Docker** (nothing else needed). This starts the API, runs the suite and exits with its result:

```bash
docker compose up --build --exit-code-from tests
```

Copy the report out, then clean up:

```bash
docker compose cp tests:/suite/target/allure-report.html .
```

```bash
docker compose down
```

To test another version of the API, set `API_REF` to a commit, branch or tag first.

**With Maven** (JDK 21 and Maven 3.9 or later), against an API that is already running:

```bash
mvn verify -Dapi.baseUri=http://localhost:8080
```

Each request may take 30 seconds. On a slow machine, raise that with `-Dapi.timeoutSeconds=60`, or
set `API_TIMEOUT_SECONDS` when using Docker.

The report is written to `target/site/allure-maven-plugin`. A browser will not open that version
straight from disk, so use `mvn allure:serve`.

**With Postman:** import the collection, set `baseUrl` if the API is not on port 8080, and run the
folders in order.

## Reading the report

In GitHub, open the run under **Actions** and click the **allure-report.html** artifact. The
**Behaviors** page groups tests by feature. Each test shows the requests it sent and the
responses it got.

This is what it looks like when the API's overlap check is removed on purpose:

![Allure report with 10 booking tests failing](docs/sample-report/overlap-check-removed.png)

## Code layout

| Path | Contents |
|---|---|
| `src/test/java/.../booking` | Booking tests, including retry safety and the conflict check |
| `src/test/java/.../cabin` | Cabin and availability tests |
| `src/test/java/.../contract` | Check that the published spec keeps every agreed response |
| `src/test/java/.../support` | Shared requests, expected bodies and the contract checker |
| `src/test/resources/contract` | The agreed OpenAPI contract |
| `Dockerfile`, `compose.yaml` | The suite's container, and how it starts with the API |
| `docker/api.Dockerfile` | Builds the API from its own repository |
| `docker/run-suite.sh` | Runs the suite and packs the report into one file |
| `.github/workflows/api-tests.yml` | The pipeline |
