# Student Résumé Builder

[Open the free browser edition](https://hemanth-13-hub.github.io/Student-Resume-Builder/) to try the eight templates, check a résumé or print it. Choose **Save as PDF** in your browser for a finished résumé. Drafts stay in the tab until you download a copy. The free edition has no accounts or server storage.

### Continue editing a draft

In [My résumés](https://hemanth-13-hub.github.io/Student-Resume-Builder/builder.html#my-resumes), select up to 20 draft files from your device. Search by role, student, file name or template and choose **Open**. The browser keeps the list in memory for this visit. Clearing the list leaves your downloaded files and the current form intact.

Use **Save draft** in the public builder to download a JSON file, even with incomplete fields. Keep this file private because it contains your personal details in plain text. Choose **Open draft** to restore the template, details and entries on another visit. The builder asks before replacing a filled form. Use **Move up** or **Move down** to reorder multiple projects, schools, positions or certificates. The preview and PDF follow the same order. Save a new draft after making changes. The checker’s separate review copy stays out of this file.

A Java web project by Last Avengers at Aditya University. Students can compare eight layouts, build a résumé with a live preview and download a PDF or editable Word document. PostgreSQL adds accounts, saved drafts, project import, private score checks and an opt-in gallery.

### Try the Java account demo on a free host

See the [Render setup guide](ops/RENDER.md) for a separate Spring Boot demo with verified email, personal drafts and score history. It uses a new Neon database, Brevo for verification and a free Render hostname. Use fictional résumé details. The Pages link above continues to run entirely in your browser.

See the [project report, diagrams and viva guide](docs/PROJECT.md). The site follows the device’s dark mode setting while keeping résumé sheets light.

### Homepage and free hosting

The homepage previews a new résumé every five seconds. Pause the slideshow, use the arrows, swipe or select a layout in the collection. Scroll down or back up to follow a ribbon of light behind the page. Both the ribbon and the curved résumé sheets read the same CSS colors as the navigation bar. Reduced motion and browsers without WebGL use the HTML preview.

The gallery serves [Three.js r180](https://github.com/mrdoob/three.js/tree/r180) under its [MIT license](src/main/resources/static/stage/LICENSE) and GSAP 3.15.1 with ScrollTrigger under the [GSAP Standard License](https://gsap.com/standard-license). All scripts load locally. [show.js](src/main/resources/static/stage/show.js) controls the palettes and slideshow. [energy.js](src/main/resources/static/stage/energy.js) anchors the 3D curve to the document so the browser scrolls it with the page. ScrollTrigger drives the twist and lighting directly from scroll progress.

With JDK 25, run `./mvnw -Dtest=PublicSiteExportTest test` (Windows `mvnw.cmd -Dtest=PublicSiteExportTest test`) to render the public files under `target/public-site`. Serve that folder over HTTP to test the modules. The Pages workflow publishes only this output from main. Run the Spring Boot app with PostgreSQL for the server-side document checks, Word downloads, accounts, GitHub imports and moderated examples.

### Check a résumé in the free browser edition

Choose **Check ATS score** on the homepage or in the builder. Open a text PDF or DOCX under 2 MB, paste up to 40,000 characters or use a copy of the builder preview. The reader works in the browser. Review the extracted text before scoring. Scans and password-protected files need a readable text copy.

Enter your target role and optionally paste the job posting. The checker recognizes a limited vocabulary of tools and skills. Use **Extra keywords** for missing terms. It looks for exact terms in Summary, Skills, Experience and Projects. Open each section to see the rules. The estimate is the percentage of applicable checks passed, rounded to the nearest whole number. An employer may use different criteria.

Select only accurate edits, then choose **Apply selected edits**. You can also type changes yourself. **Compare scores** uses the same role, keywords and original file checks. **Download text copy** saves your changes without an extra score check. Changes stay separate from the original file and the builder. **Clear all** clears the checker.

The Java export generates the role data from `ProgramCatalog` and `RoleGuide`. After exporting, run `node --test src/test/browser/rubric.test.mjs` with Node 22.7 or newer. The browser uses locally bundled [PDF.js 6.5.438](src/main/resources/static/readers/pdf-LICENSE.txt) and [fflate 0.8.4](src/main/resources/static/readers/fflate-LICENSE.txt) for file reading. PDF checks include page count. DOCX checks cover tables, multiple columns and floating text. Review other formatting and extraction order yourself.

## Choose a template

Choose a target role to see a writing tip. Your optional summary appears before the template sections. Enter a GitHub profile URL or choose **Use connected profile** under Projects. Connecting alone leaves your résumé unchanged. A manually entered URL does not verify account ownership.

Any student can choose any layout. Empty optional sections disappear. The same section order applies on screen and in the PDF and Word downloads.

| Template | First sections | Style |
| --- | --- | --- |
| Academic Classic | Education, skills | Green accent and serif name |
| Engineering | Skills, projects | Compact sans serif with dark blue headings |
| Editorial | Education, skills | Centered name and italic headings |
| Modern Minimal | Education, skills | Blue headings and side rule |
| Clinical | Education, certifications | Serif type and dark teal headings |
| Business | Experience, achievements | Centered heading and charcoal body |
| Research | Education, projects | Serif text with purple headings |
| Portfolio | Projects, skills | Bold name and rust headings |

The three field-specific layouts use a single column with no decorative rules or shading and show full profile URLs. See [CONTRIBUTING.md](CONTRIBUTING.md) for a guide to the code and tests.

## Run the Windows demo without a database

Open PowerShell in the project folder. On this computer, select the installed JDK and run the Maven Wrapper.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-25.0.5.1'
.\mvnw.cmd spring-boot:run
```

On another machine, point JAVA_HOME at your JDK 25 installation. The wrapper downloads Maven and the project dependencies on first use. If using the already-built JAR on this computer, start it directly with:

```powershell
& 'C:\Program Files\Java\jdk-25.0.5.1\bin\java.exe' -jar .\target\student-resume-builder-0.1.0.jar
```

Open <http://127.0.0.1:8080>. Try the arrows under the sample résumé. Choose **Build my résumé**, enter the username **student**, and copy the password printed after **Using generated security password** in your terminal. Spring generates a fresh demo password each time the application starts. Press Ctrl+C in the terminal to stop it.

## Register and log in with PostgreSQL

The `postgres` profile creates the `users` and `resume_drafts` tables if needed. Stop the demo first if it is using port 8080.

On the Windows machine with the dedicated project database, run this command in PowerShell. The local launcher starts PostgreSQL if needed and reads the app credential using your Windows account.

```powershell
powershell.exe -NoProfile -File "$env:LOCALAPPDATA\StudentResumeBuilder\Start-ResumeBuilder.ps1"
```

Open <http://127.0.0.1:8080>, choose a template and select **Register**. Enter an email address and a nonblank password. Registration accepts even one character, up to the [bcrypt limit of 72 UTF-8 bytes](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html#bcrypt). Choose a long, unique password for any account containing real data. The form checks email syntax. For inbox verification and password reset, see the optional delivery profile below. After registration, log in with the same email and password. The homepage opens with your selected template. Select **Build my résumé** when you are ready. Use **Log out** to end the session.

The private demo accepts short passwords. The production profile requires at least 15 characters for password-only sign-in, following [NIST length guidance](https://pages.nist.gov/800-63-4/sp800-63b.html#passwordver). Use account recovery to replace a short password.

For a separate installation, create a dedicated database named `student_resume_builder` with `resume_app` as its owner. This login needs permission to create tables and indexes. The default connection uses `127.0.0.1:55432`. Set `SPRING_DATASOURCE_URL` to your JDBC URL if your server uses another address or port. To start the app with your own password in PowerShell, run the following commands.

```powershell
$env:SPRING_PROFILES_ACTIVE = 'postgres'
$env:SPRING_DATASOURCE_PASSWORD = (Get-Credential -UserName resume_app -Message 'PostgreSQL login').GetNetworkCredential().Password
try { .\mvnw.cmd spring-boot:run } finally {
    Remove-Item Env:SPRING_DATASOURCE_PASSWORD, Env:SPRING_PROFILES_ACTIVE
}
```

Spring Boot uses the JDBC driver to open a connection. The `DatabaseCheck` class asks PostgreSQL for its database name with `SELECT current_database()`. Look for `Connected to PostgreSQL database student_resume_builder` in the startup output.

## Save and manage résumés

After signing in to the Java app, use **My résumés** on the homepage to open your student dashboard. Search by title or template and choose **Make a copy** when applying for another role. The copy has its own title and draft ID. It carries over résumé fields and layout only. Saved scores and gallery permissions remain separate.

**My account** displays your email and verification status. **Sign out other sessions** keeps your current session open. **Change password** checks the current password, clears outstanding recovery codes and requires a fresh login on all devices. Other sessions expire on their next request to this server. The account dashboard requires the PostgreSQL profile.

1. Choose a template, sign in and enter any details you have. Give the draft a title such as **Summer internship**. This title only appears in the editor and your draft list.
2. Select **Save draft** even if the résumé is incomplete. A blank title defaults to your target role or **Untitled résumé**. Wait for **Draft saved** before leaving. Saving is manual.
3. After signing back in, open **My résumés** and select **Edit** to restore the form and template. Use **Save changes** to update that draft. If you edit the same draft in two tabs, the last save wins.
4. Choose **New résumé** for a separate application. To remove a draft, expand **Delete draft**, check the title and confirm permanent deletion.

### How Java keeps each student's drafts separate

[DraftController.java](src/main/java/edu/lastavengers/resume/DraftController.java) looks up the signed-in student's account ID. The contact email on the résumé can be different. PostgreSQL links each draft to its account through the `owner_id` column.

[DraftRepository.java](src/main/java/edu/lastavengers/resume/DraftRepository.java) uses Spring's `JdbcTemplate` to run SQL. Jackson converts the Java record into JSON so the nested projects, certificates and other entries fit in a PostgreSQL `jsonb` column. The draft list reads only the title, template, ID and update time.

For example, the delete query is `DELETE FROM resume_drafts WHERE owner_id = ? AND id = ?`. Java supplies the signed-in account ID first and the draft ID second. Both must match the same row. The same ownership check applies when opening or updating a draft.

With PostgreSQL running and the database password set, run `.\mvnw.cmd "-Dtest=UserRepositoryIT,AccountFlowIT,ResumePreviewTest,DraftFlowIT" test`. [DraftFlowIT.java](src/test/java/edu/lastavengers/resume/DraftFlowIT.java) checks that a second student cannot list, read, edit or delete someone else's drafts. Test rows are rolled back.

## How Java stores a user

1. [schema.sql](src/main/resources/schema.sql) creates the table and index if they are missing. PostgreSQL assigns each row a unique numeric `id`. The index treats two email addresses that differ only in capitalization as duplicates.
2. [UserAccount.java](src/main/java/edu/lastavengers/resume/UserAccount.java) maps a Java object to one row using JPA annotations. Its constructor uses Spring Security's password encoder to populate `password_hash`. Hibernate checks that the table matches the mapping at startup.
3. [UserRepository.java](src/main/java/edu/lastavengers/resume/UserRepository.java) gives Java code a `save` method. Spring Data JPA builds the email lookup from the method name `findByEmailIgnoreCase`.

4. [RegistrationController.java](src/main/java/edu/lastavengers/resume/RegistrationController.java) handles the registration form. It validates the fields, creates a user with a hashed password and checks for duplicate email addresses.
5. [WebSecurity.java](src/main/java/edu/lastavengers/resume/WebSecurity.java) loads the account by email. Spring Security checks the password against the stored hash and starts an authenticated session. The gallery stays public, while the builder and preview require login.

With the project database running and `SPRING_DATASOURCE_PASSWORD` set in your shell, run `.\mvnw.cmd "-Dtest=UserRepositoryIT,AccountFlowIT" test`. The tests cover storage, form validation, duplicate emails, sign-in, template selection and logout. Each test rolls back its sample rows.

## Follow a single request

1. **Start Java.** The JVM calls the main method in `ResumeApplication.java`. Spring Boot starts the local web server.
2. **Browse.** When the browser requests `/`, the gallery method in `ResumeController.java` sends the available layouts to `gallery.html`. Selecting a template calls the JavaScript function `showTemplate`. It changes the sample's CSS class and updates the builder link.
3. **Sign in.** For example, choosing Editorial makes the link point to `/builder?layout=EDITORIAL`. The rules in `WebSecurity.java` require sign-in. After login, Spring always opens the homepage, even when a student started from the ATS checker or a saved draft. The gallery remembers the selected template.
4. **Enter the basics.** Name, college, degree or program and target role are required for the full preview. Pick a specialization to narrow the role suggestions, or skip it to see all roles for your program. Choose **Other** to enter a custom value in any menu.
5. **Add experience.** Open **Projects**, describe your contribution and paste a project link if you have one. Use **Add another project** for a second entry. You can also add earlier education, CGPA, skills, jobs, internships, certificates, achievements, contact details and profile links. Empty sections disappear from the résumé.
6. **Review and edit.** The live preview sits beside the form on desktop. On a phone, use **Live preview ↓** to jump to it. Select **Preview résumé** to check the complete page, then **Edit details** to return with your entries and template intact.

## How a project reaches the preview

1. [entry-fields.html](src/main/resources/templates/entry-fields.html) names the first project field `projects[0].title`. Java lists start at index zero, so the next project uses `projects[1].title`. Removing a row causes [builder.js](src/main/resources/static/builder.js) to renumber the remaining fields.
2. After a 300 millisecond pause in typing, the browser sends the current form to `POST /preview/live`. Spring groups the indexed fields into a `List<Entry>` inside [ResumeDraft.java](src/main/java/edu/lastavengers/resume/ResumeDraft.java). A Java record groups related values, such as a project's title, tools, description and link.
3. [ResumeController.java](src/main/java/edu/lastavengers/resume/ResumeController.java) returns just the résumé section of [preview.html](src/main/resources/templates/preview.html). Thymeleaf escapes the text and shows clickable links only for valid HTTP or HTTPS URLs. Both preview routes require a signed-in session and a CSRF token.
4. The full preview sends the same fields to `POST /preview`. Java checks the required fields, email and links. The **Edit details** form posts the values back to `/builder` so they stay out of the URL. This does not save a draft.

Run `.\mvnw.cmd test` to check the preview without PostgreSQL. [ResumePreviewTest.java](src/test/java/edu/lastavengers/resume/ResumePreviewTest.java) covers access, partial drafts, multiple projects, escaped text and invalid links.

## How course suggestions work

Try choosing **B.Tech**, **Computer Science and Engineering (CSE)** and **Java Backend Intern**. Switch to **MBA** and the form clears the old specialization and role. Choosing **Finance** now suggests finance internships.

You can also choose **MBBS**, skip specialization and select **Public Health Intern**. For a custom pathway, choose **Other** in each menu and enter **BFA**, **Animation** and **Storyboard Artist**.

- [ProgramCatalog.java](src/main/java/edu/lastavengers/resume/ProgramCatalog.java) uses a Java map to associate programs with specializations. Each specialization has a list of example roles. Add a new suggestion here.
- [ResumeController.java](src/main/java/edu/lastavengers/resume/ResumeController.java) passes the catalog and current draft to [builder.html](src/main/resources/templates/builder.html). Thymeleaf includes the catalog in the page.
- [programs.js](src/main/resources/static/programs.js) updates the menus when a selection changes. It copies the selected or typed values into the form fields that Java reads for the preview.

## Import a public GitHub project

Sign in with your student account, open **Projects** and choose **Connect GitHub**. Complete authorization in the new tab, then return to the editor. Select **Refresh** if necessary. The résumé form stays open during this step.

1. Pick a public repository and choose **Review project**. **Load more** fetches the next page.
2. Check the imported name, primary language and description. Describe what you personally contributed. The repository link is filled in automatically.
3. Select **Approve and add** to put the project in the editor. **Cancel** leaves your résumé alone. Use **Save changes** or **Save draft** to persist the edit.

GitHub verification applies to the connected account. It does not establish who wrote the code. Manual project entry remains available across all programs. **Disconnect GitHub** removes the stored link and leaves previously added projects intact. To revoke GitHub's authorization as well, visit [Authorized OAuth Apps](https://github.com/settings/applications).

### Local GitHub setup for the app owner

Use a dedicated [GitHub OAuth app](https://github.com/settings/applications/new). One registration serves the whole local installation. Students authorize it with their own accounts.

| Setting | Local value |
| --- | --- |
| Application name | Student Resume Builder |
| Homepage URL | `http://127.0.0.1:8080` |
| Authorization callback URL | `http://127.0.0.1:8080/github/callback` |

Set `GITHUB_CLIENT_ID` and `GITHUB_CLIENT_SECRET` in the server environment before starting the PostgreSQL profile. Keep the secret out of source files, browser JavaScript, chat and Git. For the dedicated Windows launcher, use the following PowerShell commands. Enter the client ID as the username and the client secret as the password in the local prompt.

```powershell
$oauth = Get-Credential -Message 'GitHub OAuth app client ID and client secret'
try {
    $env:GITHUB_CLIENT_ID = $oauth.UserName
    $env:GITHUB_CLIENT_SECRET = $oauth.GetNetworkCredential().Password
    powershell.exe -NoProfile -File "$env:LOCALAPPDATA\StudentResumeBuilder\Start-ResumeBuilder.ps1"
} finally {
    Remove-Item Env:GITHUB_CLIENT_ID, Env:GITHUB_CLIENT_SECRET -ErrorAction SilentlyContinue
    Remove-Variable oauth
}
```

Open the app with the same hostname used for the callback so the browser returns the correct session cookie. For a different installation, set `GITHUB_CALLBACK_URL` to the callback registered for that server and use HTTPS outside localhost. Without credentials the form still accepts manual project links.

### Follow the Java code

- [GitHubController.java](src/main/java/edu/lastavengers/resume/GitHubController.java) ties a one-time authorization request to the signed-in student. It rejects a mismatched or expired response. The `github_links` table stores the student ID, GitHub account ID and username.
- [GitHubClient.java](src/main/java/edu/lastavengers/resume/GitHubClient.java) follows [GitHub's OAuth web flow](https://docs.github.com/en/apps/oauth-apps/building-oauth-apps/authorizing-oauth-apps) with state and PKCE. It requests [public information only](https://docs.github.com/en/apps/oauth-apps/building-oauth-apps/scopes-for-oauth-apps). It uses the token for the account lookup and does not save it. Subsequent [public repository requests](https://docs.github.com/en/rest/repos/repos#list-repositories-for-a-user) are unauthenticated and subject to GitHub's rate limits. If a username changes, disconnect and reconnect.
- [github.js](src/main/resources/static/github.js) opens the review dialog, checks for duplicate links and adds the approved project to an empty or new row. It does not send résumé fields to GitHub.

With the test database configured, run `.\mvnw.cmd "-Dtest=GitHubFlowIT" test`. The test uses simulated GitHub responses and rolls back the sample accounts.

## Download a résumé

In the signed-in preview, download directly without saving a draft or checking a score. All three options use the current form and the selected template's section order.

- **Download ATS PDF** embeds [Roboto](https://central.sonatype.com/artifact/com.helger.font/ph-fonts-roboto/6.1.0), shows full profile links and uses dark text on white with no decorative bars. Names use 22 pt, section headings 14 pt and body text 11 pt. Reviewed copies also use this PDF format.
- **Template PDF** keeps the selected design, including its original fonts, colors and decorations.
- **Download Word (.docx)** creates an editable document. Use it if a PDF font lacks a character.

## Private score checks and gallery permission

Paste an optional job description to see the percentage of recognized terms mentioned in your résumé. [JobMatch.java](src/main/java/edu/lastavengers/resume/JobMatch.java) uses a finite vocabulary, ignores repeated terms and gives optional skills the same weight as requirements. It offers a practice project and counts distinct calendar months in dated Experience entries. Unrecognized terms and dates need manual review. The checklist score remains separate.

Score history starts off. Opt in to keep the date, target role and scores in **My résumés**. Only the newest 20 are displayed. Remove one entry or clear all, including older entries. The posting and résumé text are excluded from history.

With PostgreSQL enabled, sign in and select **Check ATS score**. Paste text or choose one text-based PDF or DOCX under 2,000,000 bytes. Use letters, numbers and underscores in the filename. Documents must fit within 20,000 extracted characters. The full preview also offers a text-only check.

[DocumentReader.java](src/main/java/edu/lastavengers/resume/DocumentReader.java) passes uploads to a short-lived Java process with a 128 MB heap and a 12-second timeout. Two files can be processed at once. The reader uses pipes and does not keep a copy of the file. It reads Word body paragraphs and rejects PDFs without letters on every page. Complex layouts, hidden text and OCR layers can affect extraction.

For local development with Maven the worker runs under your account. Use only trusted files in this mode. Docker Compose runs the worker in a separate non-root container with networking disabled, a read-only root filesystem and no database credentials. The only shared volume holds a Unix socket. [ReaderSocket.java](src/main/java/edu/lastavengers/resume/ReaderSocket.java) sends the format and file bytes without any student account information or filename. The Docker image sets `RESUME_READER_SOCKET=/ipc/reader.sock`. If the service is down, uploads fail and students can still paste text. Keep the socket configured in hosted environments.

[AtsRubric.java](src/main/java/edu/lastavengers/resume/AtsRubric.java) divides the number of passed checks by the applicable automated checks and rounds the percentage down. For example, 16 of 17 gives 94. The project rubric is a heuristic and cannot predict a hiring decision. PDFs get a page-count check with one page through five years and up to two beyond that. DOCX checks include tables, columns, header and footer parts, graphics, shading and explicit final-section margins when available.

[PdfFormatting.java](src/main/java/edu/lastavengers/resume/PdfFormatting.java) uses Apache PDFBox inside the reader to check font names, image resources, approximate horizontal text sizes in recognized sections and half-inch edge clearance. Edge clearance measures where the text appears. It cannot establish the original margin setting. The reader filters nonprinting text and common pure-white fills, assuming a white background. Verify any unusual backgrounds, rotations, columns, font substitutions or OCR layers yourself. The styled template PDF uses Liberation fonts, which can trigger the strict six-family check. The same checks apply to every upload.

[WordFormatting.java](src/main/java/edu/lastavengers/resume/WordFormatting.java) checks directly specified fonts and proportional line spacing. It checks sizes for paragraphs styled as Title before the first section, recognized section headings and body text after those headings. Each rule counts once if a value is available. Text directly marked hidden or pure white is excluded from the extracted copy and flagged. Check inherited styles, fixed line heights, page count, actual reading order, tenure, proofreading and official credentials by hand.

For job matching, supply exact hard and soft skill terms from the posting. Matching ignores case but preserves word forms and punctuation. The checker looks for two or three occurrences across at least two of Summary, Skills, Experience and Projects. Empty lists skip the corresponding checks. The acronym dictionary currently covers AWS, NLP, AI, ML and SQL. Dates, numbers in bullets and action verbs are pattern matches. Review the suggestions before acting on them.

[RoleGuide.java](src/main/java/edu/lastavengers/resume/RoleGuide.java) groups related roles and suggests ways to describe genuine work. For example, “Surveyed students about buying habits” counts toward the market research check. A role heading alone earns no points. Repeating a keyword earns no extra points. Custom roles without a guide use meaningful words from the title. Students can always edit their own résumé or download it directly.

### Review edits and download a private copy

Select **Show my résumé text and suggested edits, including spelling and grammar** when uploading or pasting, or **Score & review edits** from the builder preview. A standard check leaves the private editor closed and omits the résumé text from the response.

[Proofreader.java](src/main/java/edu/lastavengers/resume/Proofreader.java) offers local English suggestions for common résumé misspellings, repeated words, articles and subject–verb agreement. These limited rules can miss mistakes and can misread names or context. They do not affect the score. Check each proposed line before applying it.

[ResumeReview.java](src/main/java/edu/lastavengers/resume/ResumeReview.java) suggests up to 20 changes to headings, bullet symbols and wording. For example, “I built a survey for 25 students” can become “• Built a survey for 25 students”. [review.js](src/main/resources/static/review.js) applies one change to a matching line only when you click **Apply change**. When describing team projects, state your own contribution accurately. You can also make your own changes directly in the text box.

Review the text, including any links the file reader may have missed, and check the download approval box. Editing clears that approval. PDF and Word downloads use a new single-column layout. The original draft stays unchanged and the score refers to the original submission. Edits are temporary, so download the copy before leaving the page. No second check is required.

### Gallery permission

The score appears before the sharing question. Choosing **No, keep private** or leaving the page submits nothing for display. Checking a score does not save the checked text or score in the gallery. The sample on the homepage is fictional.

To opt in, choose **Review a copy first**, paste a separate copy with identifying or confidential information removed, review the text, check the permission box and submit. Redaction is manual. The permission covers only that submitted text. Editing or deleting a draft does not change the separate review copy.

[ScoreController.java](src/main/java/edu/lastavengers/resume/ScoreController.java) stores the approved copy, student account ID and timestamp in a private review queue. No student submissions are published automatically. Only the most recent score check in the session can submit a copy. Use **My résumés → Manage gallery permissions** to withdraw permission and delete the review copy.

### Review and publish student examples

Anyone can open **Student examples** at [the public gallery](http://127.0.0.1:8080/gallery). It displays only the separate text copies approved by both a student and an independent reviewer. The gallery does not fetch account details, private drafts, scores or uploaded files. Students can see Pending review, Published or Declined under **My résumés → Manage gallery permissions**. Withdrawal deletes the copy and its review, removing it from future gallery requests. It cannot recall copies already saved by visitors.

The reviewer list starts empty. A database operator can grant access to an existing, trusted account after independently checking its identity. Registration does not verify email ownership. Use a strong, unique password for a reviewer. In the project database, replace the example ID below with the verified user ID. Run only the command for the action you want.

```sql
-- Grant review access to the verified account.
INSERT INTO gallery_reviewers (user_id) VALUES (123) ON CONFLICT DO NOTHING;

-- Revoke that account's access.
DELETE FROM gallery_reviewers WHERE user_id = 123;
```

Sign in as the reviewer and open **Student examples → Review submissions**. The queue shows up to ten oldest pending copies from other students. [GalleryController.java](src/main/java/edu/lastavengers/resume/GalleryController.java) checks reviewer membership on each request. Review the whole copy, including names, IDs and confidential details. Automatic checks flag some contact details and links but cannot detect all identifying information. Decline questionable copies. Reviewers cannot edit a student's copy or publish their own. A declined copy requires a fresh submission to be reconsidered.

## Optional email verification and password reset

For real delivery, set `SPRING_PROFILES_ACTIVE=postgres,delivery` with an authorized mail sender. Set `MAIL_FROM`, `SMTP_HOST`, `SMTP_USERNAME`, `SMTP_PASSWORD` and optionally `SMTP_PORT` (default 587 with STARTTLS). Use environment secrets. Start the jar directly because the dedicated Windows launcher selects only the local postgres profile.

In delivery mode students request a code at registration and choose a password after proving they control the inbox. Existing unverified accounts must use the recovery link on the login page to verify and set a new password. Each new code replaces the previous one, expires after 15 minutes and works once. Requests are limited to one email per account per minute. Password changes expire the user's logged-in sessions on that instance. The local postgres profile alone keeps the original registration flow and hides mail controls.

## Container setup and checks

1. Install Docker with Compose and set a new, unique `DB_PASSWORD` in the shell. The database uses its own named volume, separate from your existing local student accounts.
2. Run `docker compose up --build` and open [the container demo](http://127.0.0.1:8082). The default configuration only binds to loopback.
3. Run `docker compose down` to stop the demo and keep the volume. Back up the volume before changing database versions.

The [CI workflow](.github/workflows/test.yml) uses an isolated PostgreSQL service and a mock inbox. For the same test suite locally, set the database environment variables for a disposable PostgreSQL database and run `.\mvnw.cmd "-Dtest=*Test,*IT" package` with JDK 25. No live mail or GitHub account is needed for these tests.

### Production deployment

Follow the [deployment and recovery guide](ops/README.md) for the separate production stack. It adds HTTPS, secure session cookies, mandatory email verification, production password checks and encrypted backup tools. The [private deployment test](.github/check-production.sh) uses a disposable inbox, a local certificate authority and fictional credentials. It checks the GitHub authorization URL without connecting a real account. Publishing the repository does not deploy a server.

## License

MIT. See [LICENSE](LICENSE).
