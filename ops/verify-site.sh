#!/usr/bin/env bash
# Read-only check of this project's public routes. Requires only curl and a hostname.
set -euo pipefail
host=${RESUME_DOMAIN:?Set RESUME_DOMAIN to the site hostname}
if [[ ! "$host" =~ ^[a-zA-Z0-9]([a-zA-Z0-9.-]*[a-zA-Z0-9])?$ || "$host" == *..* ]]; then
  echo "Use a bare hostname without a scheme, path or port." >&2
  exit 2
fi
base="https://$host"
fail() { echo "Failed: $1" >&2; exit 1; }
request() {
  # Never follow redirects or send credentials. Keep response headers in memory only.
  curl -q --silent --show-error --connect-timeout 5 --max-time 15 \
    --header 'Accept: text/html' --output /dev/null --dump-header - "$1" | tr -d '\r'
}
check_redirect() {
  local headers destination status
  headers=$(request "$1")
  status=$(awk '/^HTTP\// {code=$2} END {print code}' <<< "$headers")
  # Login can use Found or See Other. Still require the exact same-origin login URL.
  [[ "$status" == "$2" || ( "$2" == 302 && "$status" == 303 ) ]] || fail "$1 expected $2, received $status"
  destination=$(awk 'tolower($1) == "location:" {print $2}' <<< "$headers")
  if [[ "$2" == 302 && "$destination" == "/login" ]]; then destination="$base/login"; fi
  [[ "$destination" == "$3" ]] || fail "$1 redirect destination"
}

check_redirect "http://$host/" 308 "$base/"
echo "HTTP redirects to the configured HTTPS origin."
for route in / /register /login; do
  headers=$(request "$base$route")
  grep -Eq '^HTTP/[^ ]+ 200( |$)' <<< "$headers" || fail "$route did not return 200"
  grep -Eiq '^strict-transport-security:.*max-age=[1-9][0-9]*' <<< "$headers" || fail "HTTPS policy on $route"
  if [[ "$route" == /register ]]; then
    cookie=$(grep -i '^set-cookie: __Host-Resume=' <<< "$headers") || fail "registration session cookie"
    for flag in 'Secure' 'HttpOnly' 'SameSite=Lax' 'Path=/'; do
      grep -Eiq ";[[:space:]]*$flag(;|$)" <<< "$cookie" || fail "missing $flag on the session cookie"
    done
    if grep -Eiq ';[[:space:]]*Domain=' <<< "$cookie"; then fail "session cookie must be host-only"; fi
  fi
done
echo "Public pages, TLS certificate, HSTS and session cookie attributes passed."
for route in /drafts /score /builder /permissions; do
  check_redirect "$base$route" 302 "$base/login"
done
echo "Private pages redirect anonymous visitors to login."
