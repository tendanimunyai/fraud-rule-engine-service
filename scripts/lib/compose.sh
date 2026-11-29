#!/usr/bin/env sh

# Shared Docker Compose helpers. Keep all machine-specific prerequisites in one place.
# Entry-point scripts set PROJECT_ROOT because POSIX sh does not expose a sourced file's path.
: "${PROJECT_ROOT:?PROJECT_ROOT must be set before sourcing scripts/lib/compose.sh}"

require_docker() {
  if ! command -v docker >/dev/null 2>&1; then
    echo "Docker is required. Install Docker Desktop or Docker Engine with the Compose plugin." >&2
    exit 1
  fi

  if ! docker info >/dev/null 2>&1; then
    echo "Docker is installed but its daemon is not running." >&2
    exit 1
  fi

  if ! docker compose version >/dev/null 2>&1; then
    echo "Docker Compose v2 is required." >&2
    exit 1
  fi
}

compose() {
  (cd "$PROJECT_ROOT" && docker compose "$@")
}
