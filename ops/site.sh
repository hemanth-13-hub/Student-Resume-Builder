#!/usr/bin/env bash
# All sensitive settings come from the host environment.
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ "${1:-}" == verify ]]; then
  exec bash ops/verify-site.sh
fi
export COMPOSE_PROJECT_NAME=student_resume_production
export COMPOSE_FILE=compose.yaml:compose.production.yaml
docker compose config -q
if [[ "$DB_PASSWORD" == "$DB_ADMIN_PASSWORD" ]]; then
  echo 'Use distinct database credentials.' >&2
  exit 1
fi
case "${1:-}" in
  check) echo "Production settings present. Verify provider access separately." ;;
  start) docker compose up --build --detach --wait ;;
  status) docker compose ps ;;
  stop) docker compose stop ;;
  backup|restore) bash ops/database.sh "$@" ;;
  *) echo "Usage: bash ops/site.sh check|start|status|verify|stop|backup|restore FILE.age" >&2; exit 2 ;;
esac
