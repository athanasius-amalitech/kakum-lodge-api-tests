#!/bin/sh
# Runs the suite, then packs the Allure report into one HTML file that opens without a server.
# Exits with the suite's own result, so a failed test still fails the pipeline.
# There is no "set -e" on purpose: it would stop here on a failed test, before the report is built.
mvn -B verify -Dapi.baseUri="$API_BASE_URI" -Dapi.timeoutSeconds="$API_TIMEOUT_SECONDS"
suite_result=$?

.allure/allure-*/bin/allure generate --single-file --clean \
    --output target/allure-single target/allure-results || exit 1
mv target/allure-single/index.html target/allure-report.html

exit "$suite_result"
