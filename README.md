# Student Résumé Builder

A Java web project by Last Avengers at Aditya University. Visitors can compare Academic Classic, Modern Minimal and Editorial. Students can sign in, build a résumé with a live preview and save multiple drafts with PostgreSQL. The database-free demo supports previews only.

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

Open <http://127.0.0.1:8080>, choose a template and select **Register**. Enter an email address and a password of at least 15 characters, up to 72 UTF-8 bytes. The form checks email syntax. Inbox verification is a later step. After registration, log in with the same email and password. The builder opens with your selected template. Use **Log out** to end the session.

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
3. **Sign in.** For example, choosing Editorial makes the link point to `/builder?layout=EDITORIAL`. The rules in `WebSecurity.java` require sign-in. Spring then converts the layout parameter to a value in the Java `Layout` enum, which lists the supported templates.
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

## Private score checks and gallery permission

With PostgreSQL enabled, sign in and select **Check ATS score** on the homepage to paste an existing résumé, or use the same button on the full preview to check the generated text. The result is an equal-weight checklist for email, education, skills, practical experience and, when available, a target-role keyword outside the exact role title. It measures text matches only. It cannot predict a hiring decision or assess document formatting.

The score appears before the sharing question. Choosing **No, keep private** or leaving the page submits nothing for display. Checking a score does not save the checked text or score in the gallery. The sample on the homepage is fictional.

To opt in, choose **Review a copy first**, paste a separate copy with identifying or confidential information removed, review the text, check the permission box and submit. Redaction is manual. The permission covers only that submitted text. Editing or deleting a draft does not change the separate review copy.

[ScoreController.java](src/main/java/edu/lastavengers/resume/ScoreController.java) stores the approved copy, student account ID and timestamp in a private review queue. No student submissions are published automatically. Only the most recent score check in the session can submit a copy. Use **My résumés → Manage gallery permissions** to withdraw permission and delete the review copy.

File uploads, exports, more detailed role feedback and publication of reviewed examples are later milestones.

## License

MIT. See [LICENSE](LICENSE).
