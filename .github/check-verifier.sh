#!/usr/bin/env bash
# Exercise failure modes with synthetic headers. No network access is required.
set -euo pipefail
export RESUME_DOMAIN=demo.example.org
curl() {
  case "${!#}" in
    http:*) printf 'HTTP/1.1 308\r\nLocation: https://demo.example.org/\r\n' ;;
    */drafts|*/score|*/builder|*/permissions)
      printf 'HTTP/2 %s\r\nlocation: %s\r\n' "${LOGIN_STATUS:-302}" "${LOGIN_PATH:-/login}" ;;
    *) printf 'HTTP/2 200\r\nstrict-transport-security: max-age=1234\r\nset-cookie: __Host-Resume=fake-session; Path=/; HttpOnly; SameSite=Lax; %s\r\n' "${FLAG:-Secure}" ;;
  esac
}
export -f curl
bash ops/site.sh verify
LOGIN_STATUS=303 LOGIN_PATH=https://demo.example.org/login bash ops/site.sh verify
if LOGIN_STATUS=200 bash ops/site.sh verify >/dev/null 2>&1; then exit 1; fi
if FLAG=Insecure bash ops/site.sh verify >/dev/null 2>&1; then exit 1; fi
if LOGIN_PATH=https://other.example.org/login bash ops/site.sh verify >/dev/null 2>&1; then exit 1; fi
if RESUME_DOMAIN=https://demo.example.org bash ops/site.sh verify >/dev/null 2>&1; then exit 1; fi
echo "Rejected missing Secure, an off-site redirect and a malformed hostname."
