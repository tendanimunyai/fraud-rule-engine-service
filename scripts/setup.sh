#!/usr/bin/env sh
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
PROJECT_ROOT=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
. "$SCRIPT_DIR/lib/compose.sh"

require_docker
if ! compose up --build --wait --wait-timeout 120; then
  compose ps --all
  compose logs --tail 50 app
  exit 1
fi
compose ps
echo "Fraud Rule Engine is available at http://localhost:${APP_PORT:-8080}"
echo "Swagger UI: http://localhost:${APP_PORT:-8080}/swagger-ui/index.html"
