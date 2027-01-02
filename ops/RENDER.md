# Host a Java demo with student accounts

This setup runs one Spring Boot container on the [Render free plan](https://render.com/docs/free). Render supplies an HTTPS address. The service sleeps after 15 idle minutes and a cold start can take about a minute. A restart ends sessions and discards unsaved edits. PostgreSQL keeps saved drafts separately.

Use this setup for demonstrations with fictional résumé details. Check provider quotas and keep all plans free. Stop at any payment or upgrade prompt. For real student records, plan for data retention, deletion, monitoring and tested backups. See the [self-hosted deployment guide](README.md) for the full stack with an isolated document reader.

## Prepare private settings

1. Create a separate project on the [Neon Free plan](https://neon.com/pricing), preferably near Singapore. Use an empty database and a role that can create tables in it. Leave the local student database on your computer. In **Connect**, select a direct connection. Use the individual values in the table below.
2. Create and verify a [Brevo sender](https://help.brevo.com/hc/en-us/articles/208836149-Create-a-new-sender-From-name-and-From-email). Confirm that transactional sending is enabled. Create a dedicated API key. The app calls the [transactional email API](https://developers.brevo.com/reference/send-transac-email) because [Render blocks SMTP on free web services](https://render.com/docs/outbound-connections).
3. Open [Deploy to Render](https://render.com/deploy?repo=https://github.com/hemanth-13-hub/Student-Resume-Builder) for this repository. For a fork, change the repository URL in the link. Check the plan shows **one free web service**, then enter the six values in Render. Keep credentials out of Git, screenshots, logs and chat.

| Render setting | Where to find it |
| --- | --- |
| `NEON_HOST` | Hostname ending in `.neon.tech` without scheme, credentials, port, or path |
| `NEON_DATABASE` | Database name, usually `neondb` |
| `SPRING_DATASOURCE_USERNAME` | Database role |
| `SPRING_DATASOURCE_PASSWORD` | Raw database password |
| `MAIL_FROM` | Verified sender email address |
| `BREVO_API_KEY` | Transactional API key |

The [Blueprint](../render.yaml) selects `postgres,production,render` in that order. Keep this order so the [host settings](../src/main/resources/application-render.properties) override the local database URL. Java checks the database certificate and hostname, requires email verification and uses secure session cookies. New passwords require 15 or more characters within 72 UTF-8 bytes.

## Verify the demo

1. Wait for the deployment to become live. Open the assigned HTTPS address. The path `/ready` should return HTTP 200 and an empty body. This checks app readiness only.
2. Open `/drafts` in a private window. It should redirect to login. Register with an inbox you control, enter the code within 15 minutes and set your password. Login should return to the homepage.
3. Open **My résumés**, save a fictional draft, sign out, then sign in and reopen it. Check password recovery with a fresh code. If mail fails, verify the sender and sending quota before requesting a new code.
4. Open **Check ATS score**. Read a sample PDF or DOCX, review the text, then submit it. The file stays in the browser. This edition scores the submitted text. The full Compose setup also checks document formatting. Saving scores and sharing a separate gallery copy remain optional.

GitHub project import is optional. Register a separate OAuth application with the assigned HTTPS homepage and the same origin plus `/github/callback`. Add `GITHUB_CLIENT_ID` and `GITHUB_CLIENT_SECRET` together in the service environment. Keep local OAuth credentials separate.
