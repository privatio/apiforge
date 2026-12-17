#!/usr/bin/env bash
# Demonstration scenario of section 7.2: the Report Service goes down, results stay available,
# the report is kept PENDING, then archived after the service comes back.
# Needs: docker compose, curl, jq. Run from the repository root with the stack up.
set -euo pipefail

GW="${GW:-http://localhost:8080}"
API="$GW/api/v1"
post() { curl -fsS -X POST "$1" -H 'Content-Type: application/json' -d "$2"; }
wait_for() { # $1 = description, $2 = jq filter that must print "true", $3 = url, $4 = timeout in s
  local deadline=$((SECONDS + $4))
  until [ "$(curl -fsS "$3" | jq -r "$2")" = "true" ]; do
    [ $SECONDS -ge $deadline ] && { echo "timeout waiting for: $1"; exit 1; }
    sleep 2
  done
}

echo "== 1. Stop the Report Service"
docker compose stop report-service

echo "== 2. Run a collection from the API"
COL_ID=$(post "$API/collections" "{\"name\":\"Resilience $(date +%s)\"}" | jq -r .id)
post "$API/collections/$COL_ID/requests" '{"name":"Health","type":"REST","method":"GET","url":"http://sandbox:8084/health"}' > /dev/null
post "$API/collections/$COL_ID/requests" '{"name":"Users","type":"REST","method":"GET","url":"http://sandbox:8084/api/users"}' > /dev/null
RUN_ID=$(post "$API/collections/$COL_ID/runs" '{}' | jq -r .runId)
wait_for "run completed" '.status == "COMPLETED"' "$API/runs/$RUN_ID" 30

echo "== 3. Execution results are still available"
curl -fsS "$API/runs/$RUN_ID" | jq '{status, completed, successCount, failureCount}'

echo "== 4. The report is kept with status PENDING"
wait_for "report PENDING" '.reportStatus == "PENDING"' "$API/runs/$RUN_ID" 60
curl -fsS "$API/reports/$RUN_ID" | jq '{submissionStatus, attempts, lastError}'

echo "== 5. Restart the Report Service"
docker compose start report-service

echo "== 6. The periodic retry resubmits the report: status becomes SUBMITTED"
wait_for "report SUBMITTED" '.submissionStatus == "SUBMITTED"' "$API/reports/$RUN_ID" 180
curl -fsS "$API/reports/$RUN_ID" | jq '{submissionStatus, attempts, archivedAt}'
echo "Done: the report was archived without losing the execution results."
