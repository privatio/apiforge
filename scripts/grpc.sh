#!/usr/bin/env bash
# Calls the Runner Service gRPC API directly with grpcurl (reflection is enabled).
# Needs: grpcurl (https://github.com/fullstorydev/grpcurl). Stack running.
set -euo pipefail

RUNNER="${RUNNER:-localhost:9090}"
SVC=runner.v1.RunnerService
ID="manual-$(date +%s)"
g() { grpcurl -plaintext "$@"; }

echo "== Services and methods exposed by the Runner"
g "$RUNNER" list
g "$RUNNER" describe $SVC

echo; echo "== RunRequest (unary): REST call to the sandbox"
g -d "{\"execution_id\":\"$ID-1\",\"request\":{\"request_id\":\"r1\",\"name\":\"health\",\"kind\":\"REST\",\"method\":\"GET\",\"url\":\"http://sandbox:8084/health\"}}" \
  "$RUNNER" $SVC/RunRequest

echo; echo "== RunRequest: SOAP call to the sandbox"
g -d "{\"execution_id\":\"$ID-2\",\"request\":{\"request_id\":\"r2\",\"name\":\"soap\",\"kind\":\"SOAP\",\"method\":\"POST\",\"url\":\"http://sandbox:8084/soap\",\"soap_action\":\"urn:greet\",\"body\":\"<soapenv:Envelope xmlns:soapenv='http://schemas.xmlsoap.org/soap/envelope/'><soapenv:Body><name>Bob</name></soapenv:Body></soapenv:Envelope>\"}}" \
  "$RUNNER" $SVC/RunRequest

echo; echo "== RunCollection (server streaming): one result is streamed per request"
g -d "{\"execution_id\":\"$ID-3\",\"collection_id\":\"manual\",\"requests\":[
  {\"request_id\":\"a\",\"name\":\"health\",\"kind\":\"REST\",\"method\":\"GET\",\"url\":\"http://sandbox:8084/health\"},
  {\"request_id\":\"b\",\"name\":\"slow 1s\",\"kind\":\"REST\",\"method\":\"GET\",\"url\":\"http://sandbox:8084/delay/1000\"},
  {\"request_id\":\"c\",\"name\":\"server error\",\"kind\":\"REST\",\"method\":\"GET\",\"url\":\"http://sandbox:8084/status/500\"}]}" \
  "$RUNNER" $SVC/RunCollection

echo; echo "== Target errors are results, not gRPC errors"
echo "-- timeout (status TIMEOUT)"
g -d "{\"execution_id\":\"$ID-4\",\"request\":{\"request_id\":\"t\",\"name\":\"timeout\",\"kind\":\"REST\",\"method\":\"GET\",\"url\":\"http://sandbox:8084/delay/3000\",\"timeout_ms\":500}}" \
  "$RUNNER" $SVC/RunRequest
echo "-- internal destination (status BLOCKED by the SSRF protection)"
g -d "{\"execution_id\":\"$ID-5\",\"request\":{\"request_id\":\"s\",\"name\":\"ssrf\",\"kind\":\"REST\",\"method\":\"GET\",\"url\":\"http://169.254.169.254/latest/meta-data/\"}}" \
  "$RUNNER" $SVC/RunRequest

echo; echo "== Malformed calls are gRPC errors (expect INVALID_ARGUMENT)"
g -d "{\"execution_id\":\"$ID-6\",\"collection_id\":\"x\"}" "$RUNNER" $SVC/RunCollection || true
g -d "{\"execution_id\":\"$ID-7\",\"request\":{\"url\":\"not a url\"}}" "$RUNNER" $SVC/RunRequest || true
