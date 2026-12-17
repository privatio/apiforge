#!/usr/bin/env bash
# Runs the unit and integration tests of every Java service.
# Needs: JDK 17, Maven. The first run downloads dependencies (and protoc for the gRPC services).
set -euo pipefail
cd "$(dirname "$0")/.."

for svc in report-service runner-service workspace-service api-gateway; do
  echo "=================== $svc"
  (cd "$svc" && mvn -B -q test)
done
echo "All tests passed."
