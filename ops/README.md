# Deployment and recovery

Use one Linux server with Docker Compose v2.24.4 or newer, Bash and [age](https://github.com/FiloSottile/age). The local Windows demo stays separate. The production stack has its own project name and database volume. Only Caddy publishes ports. Never expose the app or PostgreSQL directly.

## Configure a host

Keep a reviewed, administrator-owned checkout in `/opt/student-resume-builder`. Provide the following values through the server's environment. Keep secrets outside the checkout. Avoid printing the rendered Compose configuration or putting credentials on command lines.

| Environment setting | Value |
| --- | --- |
| `RESUME_DOMAIN` | Bare DNS name you control, without a scheme, path or port |
| `RESUME_BIND` | Defaults to loopback. For a public deployment use the server's listening address and allow inbound TCP ports 80 and 443 |
| `DB_ADMIN_PASSWORD`, `DB_PASSWORD` | Separate randomly generated administrator and application passwords. Set before first start |
| `MAIL_FROM`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD` | Verified sender and authenticated STARTTLS server. Port defaults to 587 |
| `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET` | Credentials of a dedicated production OAuth app registered with GitHub |
| `BACKUP_DIR`, `BACKUP_RECIPIENT` | Private absolute directory outside the checkout and public age recipient |

Set the GitHub app homepage to `https://YOUR_DOMAIN/` and its callback to `https://YOUR_DOMAIN/github/callback`. Replace `YOUR_DOMAIN` with the same hostname as `RESUME_DOMAIN`. Keep the local OAuth app separate. Configure DNS before requesting a public certificate. [Caddy manages HTTPS](https://caddyserver.com/docs/automatic-https) and redirects HTTP. Preserve its certificates volume.

Run these commands after exporting the settings on the authorized server.

```bash
bash ops/site.sh check
bash ops/site.sh start
bash ops/site.sh status
curl --fail --retry 10 --retry-all-errors "https://$RESUME_DOMAIN/register" -o /dev/null
bash ops/site.sh verify
```

After startup, repeat `RESUME_DOMAIN=YOUR_DOMAIN bash ops/site.sh verify` from outside the server using your actual hostname. This command only needs Bash, curl and the hostname. It checks the HTTP redirect, certificate, HTTPS policy, registration cookie and anonymous access to the builder, saved drafts, score checker and permissions. It never follows redirects, registers users or uploads files. A pass covers the tested routes only. The private CI rehearsal uses the same script with its temporary certificate authority.

The check validates configuration presence. Test a real inbox, reset, login, GitHub connection, download and upload with a fictional résumé before inviting students. The production profile requires a verified address and 15 or more password characters within 72 UTF-8 bytes. Local accounts with short passwords need recovery. The site limits account requests to 15 per IP and action per minute on one server. Review rate limits for shared campus addresses. No gallery reviewer is assigned automatically.

Use `bash ops/site.sh stop` to stop the stack while keeping its data. Changing password variables alone does not rotate credentials in an initialized PostgreSQL volume.

## Encrypted backups

Generate an age identity on a separate trusted machine. Protect the private key offline and put only the public recipient on the server. Losing the private key makes recovery impossible.

```bash
age-keygen -o recovery.key
age-keygen -y recovery.key
```

Run `bash ops/site.sh backup` on the server. The command streams a PostgreSQL archive through age and prints the completed file path. The archive contains private student records and password hashes. It excludes one-time confirmation codes. Copy completed `.age` files to restricted storage away from the host, define retention and monitor failures. Keep separate copies of the site settings and recovery key.

For daily backups at 02:00 UTC, supply the same production settings in a root-only `/etc/student-resume-builder/site.env` file with one `KEY=value` per line. Include the backup directory and recipient. Install these units from the reviewed checkout as administrator.

```bash
install -m 0644 ops/resume-backup.service ops/resume-backup.timer /etc/systemd/system/
systemctl daemon-reload
systemctl start resume-backup.service
systemctl enable --now resume-backup.timer
systemctl list-timers resume-backup.timer
```

## Restore into a new database

Run recovery only with a trusted archive on an isolated recovery host with the same stack running. Mount the private key temporarily. The restore command creates a separate database and prints its name on success. It leaves the current database untouched.

```bash
BACKUP_IDENTITY=/secure/recovery.key bash ops/site.sh restore /secure/backup.age
```

Before switching, check the recovered users, drafts and access permissions. Reconcile any later account deletions or withdrawn gallery permissions to prevent republishing a withdrawn copy. Pause writes and record the current database name. Set `RESUME_DATABASE` to the restored name on the host and in the backup service environment, then run `bash ops/site.sh start`. Verify sign-in, drafts and a fresh backup. To roll back, restore the prior setting and start again. The initial database is `student_resume_builder`. Remove access to the private key after recovery.
