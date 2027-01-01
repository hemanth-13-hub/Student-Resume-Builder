#!/usr/bin/env bash
# Only run in CI on the disposable Compose stack. The test stops the reader.
set -euo pipefail
test "${GITHUB_ACTIONS:-}" = true
base=http://127.0.0.1:8082
dir=$(mktemp -d)
touch "$dir/session"
request() {
  curl --fail --silent --show-error --max-time 25 -b "$dir/session" -c "$dir/session" "$@"
}
csrf() {
  request "$base/$1" | sed -n 's/.*name="_csrf" value="\([^"]*\)".*/\1/p' | sed -n '1p'
}
expect() {
  if ! grep -Fq "$1" "$dir/page"; then
    echo "Expected $1"
    grep -E 'role="alert"|<h1' "$dir/page" || true
    exit 1
  fi
}

reader=$(docker compose ps -q reader)
test "$(docker inspect --format '{{.HostConfig.NetworkMode}}' "$reader")" = none
test "$(docker inspect --format '{{.HostConfig.ReadonlyRootfs}}' "$reader")" = true
docker compose exec -T reader sh -ec 'test -z "$SPRING_DATASOURCE_PASSWORD$DB_PASSWORD" && test -S /ipc/reader.sock'

email=reader@example.org
password=$(openssl rand -hex 20)
request "$base/register" --data-urlencode "_csrf=$(csrf register)" -d "email=$email&password=$password" -o /dev/null
request "$base/login" --data-urlencode "_csrf=$(csrf login)" -d "username=$email&password=$password" -o /dev/null
token=$(csrf score)
test -n "$token"
upload() {
  request "$base/score" -F "_csrf=$token" -F 'role=Finance Intern' -F "file=@$1" -o "$dir/page"
}
for format in pdf docx; do
  file="$dir/Student_Resume.$format"
  request "$base/download/$format" --data-urlencode "_csrf=$token" \
    -d 'name=Private+Student&college=Example+University&program=MBA&role=Finance+Intern&experience=Developed+a+budget' -o "$file"
  upload "$file"
  expect 'Checklist score'
  if [[ "$format" == pdf ]]; then
    grep -F -A1 '<strong>PDF font names</strong>' "$dir/page" | grep -F 'Passed' >/dev/null
  fi
  if grep -Fq 'Private Student' "$dir/page"; then exit 1; fi
  echo "$format download and upload passed"
done

echo 'Invalid document' > "$dir/Invalid.pdf"
upload "$dir/Invalid.pdf"
expect 'Choose a readable'
docker compose stop reader
upload "$file"
expect 'reader is unavailable'
request "$base/score" --data-urlencode "_csrf=$token" -d 'role=Finance+Intern&resume=Developed+a+budget' -o "$dir/page"
expect 'Checklist score'
