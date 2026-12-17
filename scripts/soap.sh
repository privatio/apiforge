#!/usr/bin/env bash
# Calls the Report Service SOAP API directly with curl: operations and the three SOAP Faults.
# Needs: curl. Stack running.
set -euo pipefail

SOAP="${SOAP:-http://localhost:8083/ws}"
NS="http://apiforge.com/report"
ID="soap-$(date +%s)"

call() { # $1 = body of the SOAP Body
  curl -sS -X POST "$SOAP" -H 'Content-Type: text/xml; charset=utf-8' -d \
"<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\" xmlns:r=\"$NS\"><soapenv:Body>$1</soapenv:Body></soapenv:Envelope>"
  echo; echo
}

report() { # $1 id, $2 total, $3 ok, $4 failed
  echo "<r:SubmitReportRequest><r:report><r:executionId>$1</r:executionId><r:campaignName>Manual SOAP test</r:campaignName><r:totalRequests>$2</r:totalRequests><r:successCount>$3</r:successCount><r:failureCount>$4</r:failureCount><r:totalDurationMs>1200</r:totalDurationMs><r:status>COMPLETED</r:status></r:report></r:SubmitReportRequest>"
}

echo "== WSDL generated from the XSD:  $SOAP/reports.wsdl"
curl -sS "$SOAP/reports.wsdl" | head -c 300; echo; echo

echo "== SubmitReport"
call "$(report "$ID" 5 4 1)"

echo "== GetReport"
call "<r:GetReportRequest><r:executionId>$ID</r:executionId></r:GetReportRequest>"

echo "== ListReports"
call "<r:ListReportsRequest/>"

echo "== Fault DuplicateReport (same execution id again)"
call "$(report "$ID" 5 4 1)"

echo "== Fault InvalidReportPayload (4 + 0 does not equal 5)"
call "$(report "$ID-bad" 5 4 0)"

echo "== Fault ExecutionNotFound"
call "<r:GetReportRequest><r:executionId>does-not-exist</r:executionId></r:GetReportRequest>"
