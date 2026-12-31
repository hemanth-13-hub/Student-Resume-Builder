#!/usr/bin/env bash
# Run from the project root with the production Compose environment selected.
set -euo pipefail
umask 077
db() {
  docker compose exec -T db "$@"
}
case "${1:-}" in
  backup)
    : "${BACKUP_RECIPIENT:?Set the public age recipient}" "${BACKUP_DIR:?Set a private backup directory}"
    mkdir -p "$BACKUP_DIR"
    archive=$(mktemp "$BACKUP_DIR/resumes-$(date -u +%Y%m%dT%H%M%SZ)-XXXXXXXX")
    db pg_dump -U resume_app -d "${RESUME_DATABASE:-student_resume_builder}" -Fc \
      --exclude-table-data=public.account_codes |
      age -r "$BACKUP_RECIPIENT" > "$archive"
    mv "$archive" "$archive.age"
    echo "$archive.age"
    ;;
  restore)
    : "${BACKUP_IDENTITY:?Set the path to the private age key}" "${2:?Specify an encrypted backup}"
    # Never overwrite an existing database. Failed restores also stay disconnected.
    target=restored_$(date -u +%Y%m%d_%H%M%S)_$RANDOM
    db createdb -U resume_admin -O resume_app "$target"
    age -d -i "$BACKUP_IDENTITY" "$2" |
      db pg_restore --single-transaction --exit-on-error --no-owner --no-privileges -U resume_app -d "$target"
    db psql -U resume_app -d "$target" -Xq -v ON_ERROR_STOP=1 -c 'SELECT id FROM users LIMIT 0; SELECT id FROM resume_drafts LIMIT 0' >/dev/null
    echo "$target"
    ;;
  *)
    echo "Usage: bash ops/database.sh backup | restore FILE.age" >&2
    exit 2
    ;;
esac
