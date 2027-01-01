#!/usr/bin/env bash
# Private, disposable runner. All accounts and credentials below are fictional.
set -euo pipefail
test "${GITHUB_ACTIONS:-}" = true
export COMPOSE_PROJECT_NAME=resume_ci_production
export COMPOSE_FILE=compose.yaml:compose.production.yaml:.github/compose.inbox.yaml
export RESUME_DOMAIN=localhost RESUME_BIND=127.0.0.1
export SMTP_HOST=inbox SMTP_PORT=1025 SMTP_USERNAME=student SMTP_PASSWORD=test-only
export MAIL_FROM=noreply@example.org GITHUB_CLIENT_ID=ci-only GITHUB_CLIENT_SECRET=ci-only
export DB_PASSWORD=$(openssl rand -hex 24) DB_ADMIN_PASSWORD=$(openssl rand -hex 24)
export TEST_DIR=$(mktemp -d)
cd "$GITHUB_WORKSPACE"
openssl req -x509 -newkey rsa:2048 -nodes -days 1 -subj /CN=inbox -addext subjectAltName=DNS:inbox \
  -keyout "$TEST_DIR/key.pem" -out "$TEST_DIR/cert.pem" 2>/dev/null
keytool -importcert -noprompt -keystore "$TEST_DIR/smtp.p12" -storepass changeit -file "$TEST_DIR/cert.pem"
chmod 644 "$TEST_DIR"/{key.pem,cert.pem,smtp.p12}
cleanup() {
  if [[ $? != 0 ]]; then
    docker compose logs --tail 45 app db edge inbox || true
  fi
  docker compose down --volumes
}
docker compose config -q
bash ops/site.sh check
bash .github/check-verifier.sh
for script in ops/*.sh; do bash -n "$script"; done
systemd-analyze calendar '*-*-* 02:00:00 UTC' >/dev/null
trap cleanup EXIT
docker compose up --build -d --wait
test -z "$(docker port "$(docker compose ps -q app)")"
test "$(curl -sS -o /dev/null -w '%{http_code}' http://localhost/)" = 308
docker compose cp edge:/data/caddy/pki/authorities/local/root.crt "$TEST_DIR/root.crt"
touch "$TEST_DIR/cookies"
request() {
  curl --cacert "$TEST_DIR/root.crt" -fsS -b "$TEST_DIR/cookies" -c "$TEST_DIR/cookies" "$@"
}
csrf() {
  request "https://localhost/$1" | sed -n 's/.*name="_csrf" value="\([^"]*\)".*/\1/p' | sed -n '1p'
}
post() {
  request "https://localhost/$1" --data-urlencode "_csrf=$(csrf "$1")" -d "$2" -o "$TEST_DIR/page" -D "$TEST_DIR/headers"
}
request --retry 20 --retry-all-errors --retry-delay 3 -D "$TEST_DIR/headers" https://localhost/register -o "$TEST_DIR/page"
grep -qi '^strict-transport-security:' "$TEST_DIR/headers"
grep -Eiq '^set-cookie: __Host-Resume=.*Secure.*HttpOnly.*SameSite=Lax' "$TEST_DIR/headers"
echo "HTTPS and cookie checks passed"
CURL_CA_BUNDLE="$TEST_DIR/root.crt" bash ops/site.sh verify
post register 'email=student@example.org'
message=$(curl -fsS http://127.0.0.1:8025/api/v1/messages | jq -er '.messages[0].ID')
code=$(curl -fsS "http://127.0.0.1:8025/api/v1/message/$message" | jq -r .Text | grep -Eo '[a-f0-9]{32}')
test -n "$code"
post account/confirm "code=$code&password=1"
grep -q 'at least 15 characters' "$TEST_DIR/page"
password=$(openssl rand -hex 24)
post account/confirm "code=$code&password=$password"
post login "username=student@example.org&password=$password"
grep -Eiq '^location: (https://localhost)?/[[:space:]]*$' "$TEST_DIR/headers"
request https://localhost/github/connect --data-urlencode "_csrf=$(csrf score)" -o /dev/null -D "$TEST_DIR/headers"
grep -qi '^location: https://github.com/login/oauth/authorize' "$TEST_DIR/headers"
grep -Eiq 'redirect_uri=https(:|%3A)(/|%2F){2}localhost(/|%2F)github(/|%2F)callback' "$TEST_DIR/headers"
echo "Inbox confirmation, sign-in and OAuth redirect checks passed"
sql() {
  docker compose exec -T db psql -XAtq -v ON_ERROR_STOP=1 -U resume_app -d "$1" -c "$2"
}
source_db=student_resume_builder
test "$(sql "$source_db" 'SHOW is_superuser')" = off
sql "$source_db" "INSERT INTO resume_drafts(owner_id,title,layout,content) SELECT id,'Example','CLASSIC','{}' FROM users;
  INSERT INTO account_codes(user_id,digest) SELECT id,'test' FROM users"
export BACKUP_DIR="$TEST_DIR/backups" BACKUP_IDENTITY="$TEST_DIR/key"
age-keygen -o "$BACKUP_IDENTITY"
export BACKUP_RECIPIENT=$(age-keygen -y "$BACKUP_IDENTITY")
archive=$(bash ops/database.sh backup)
restored=$(bash ops/database.sh restore "$archive")
test "$restored" != "$source_db"
test "$(sql "$restored" 'SELECT count(*) FROM users WHERE email_verified')" = 1
test "$(sql "$restored" 'SELECT title FROM resume_drafts')" = Example
test "$(sql "$restored" 'SELECT count(*) FROM account_codes')" = 0
test "$(sql "$source_db" 'SELECT count(*) FROM account_codes')" = 1
echo "Encrypted backup and separate restore passed"
