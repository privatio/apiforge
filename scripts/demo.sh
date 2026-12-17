#!/usr/bin/env bash
# End-to-end demo through the API Gateway with curl: create data, run a collection,
# watch results arrive over SSE, then read the report.
# Needs: curl, jq. Stack running (docker compose up --build).
set -euo pipefail

GW="${GW:-http://localhost:8080}"
API="$GW/api/v1"
STAMP="$(date +%s)"

post() { curl -fsS -X POST "$1" -H 'Content-Type: application/json' -d "$2"; }

echo "== 1. Environment with a variable"
ENV_ID=$(post "$API/environments" \
  "{\"name\":\"Sandbox $STAMP\",\"variables\":{\"target\":\"http://sandbox:8084\"}}" | jq -r .id)
echo "environment: $ENV_ID"

echo "== 2. Collection with six requests (REST, SOAP, 404, timeout, blocked destination)"
COL_ID=$(post "$API/collections" "{\"name\":\"Demo $STAMP\"}" | jq -r .id)
add() { post "$API/collections/$COL_ID/requests" "$1" > /dev/null; }
add '{"name":"Health","type":"REST","method":"GET","url":"{{target}}/health"}'
add '{"name":"List users","type":"REST","method":"GET","url":"{{target}}/api/users"}'
add '{"name":"Not found","type":"REST","method":"GET","url":"{{target}}/status/404"}'
add '{"name":"SOAP greet","type":"SOAP","url":"{{target}}/soap","soapAction":"urn:greet","body":"<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\"><soapenv:Body><name>Alice</name></soapenv:Body></soapenv:Envelope>"}'
add '{"name":"Timeout (500 ms vs 3 s)","type":"REST","method":"GET","url":"{{target}}/delay/3000","timeoutMs":500}'
add '{"name":"Blocked (SSRF)","type":"REST","method":"GET","url":"http://localhost:8082/actuator/health"}'
echo "collection: $COL_ID"

echo "== 3. Run the collection"
RUN_ID=$(post "$API/collections/$COL_ID/runs" "{\"environmentId\":\"$ENV_ID\"}" | jq -r .runId)
echo "run: $RUN_ID"

echo "== 4. Results as they arrive (SSE)"
# The server ends the stream after the 'report' event.
curl -fsSN --max-time 60 "$API/runs/$RUN_ID/events" | while IFS= read -r line; do
  case "$line" in
    event:*) EVENT="${line#event:}" ;;
    data:*)
      DATA="${line#data:}"
      case "${EVENT# }" in
        result)    echo "$DATA" | jq -r '"  [\(.index + 1)/\(.total)] \(.requestName): \(.status) \(.httpStatus) in \(.durationMs) ms \(.errorMessage // "")"' ;;
        failure)   echo "  FAILURE: $DATA" ;;
        completed) echo "$DATA" | jq -r '"  completed: \(.status), \(.successCount) ok / \(.failureCount) failed"' ;;
        report)    echo "$DATA" | jq -r '"  report submission: \(.submissionStatus)"' ;;
      esac ;;
  esac
done

echo "== 5. Run status and report"
curl -fsS "$API/runs/$RUN_ID" | jq '{status, completed, successCount, failureCount, reportStatus}'
curl -fsS "$API/reports/$RUN_ID" | jq .
