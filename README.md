# Student Résumé Builder

A Java web project by Last Avengers at Aditya University. Visitors can compare Academic Classic, Modern Minimal and Editorial. A signed-in demo student can preview a résumé in the selected layout. The app runs on your own computer. Form entries last only for the request.

## Run on Windows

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

## Run with PostgreSQL

The default demo starts independently of PostgreSQL. The optional `postgres` profile tests a database connection at startup. Résumé previews still exist only for the current request.

On the Windows machine with the dedicated project database, run this command in PowerShell. The local launcher starts PostgreSQL if needed and reads the app credential using your Windows account.

```powershell
powershell.exe -NoProfile -File "$env:LOCALAPPDATA\StudentResumeBuilder\Start-ResumeBuilder.ps1"
```

For a separate installation, create a database named `student_resume_builder` and a login named `resume_app` with permission to connect. The default connection uses `127.0.0.1:55432`. Set `SPRING_DATASOURCE_URL` to your JDBC URL if your server uses another address or port. To start the app with your own password in PowerShell, run:

```powershell
$env:SPRING_PROFILES_ACTIVE = 'postgres'
$env:SPRING_DATASOURCE_PASSWORD = (Get-Credential -UserName resume_app -Message 'PostgreSQL login').GetNetworkCredential().Password
try { .\mvnw.cmd spring-boot:run } finally {
    Remove-Item Env:SPRING_DATASOURCE_PASSWORD, Env:SPRING_PROFILES_ACTIVE
}
```

Spring Boot uses the JDBC driver to open a connection. The `DatabaseCheck` class asks PostgreSQL for its database name with `SELECT current_database()`. Look for `Connected to PostgreSQL database student_resume_builder` in the startup output. The database login and the demo website login serve different purposes.

## Follow a single request

1. **Start Java.** The JVM calls the main method in `ResumeApplication.java`. Spring Boot starts the local web server.
2. **Browse.** When the browser requests `/`, the gallery method in `ResumeController.java` sends the available layouts to `gallery.html`. Selecting a template calls the JavaScript function `showTemplate`. It changes the sample's CSS class and updates the builder link.
3. **Sign in.** For example, choosing Editorial makes the link point to `/builder?layout=EDITORIAL`. The rules in `WebSecurity.java` require sign-in. Spring then converts the layout parameter to a value in the Java `Layout` enum, which lists the supported templates.
4. **Describe your work.** Enter your name, college, degree and target role. The program field accepts a suggestion or your own text. Specialization and experience are optional. For experience, describe your contribution to a project, placement or other activity.
5. **Preview.** Submitting the form sends a POST request to `/preview`. A hidden field carries the selected layout. Spring binds the student details to a Java `Draft` record. The controller checks required fields and passes the record to Thymeleaf, which places the values in `preview.html`. The preview uses the same layout styles as the homepage sample.

This milestone uses one local demo account. Individual accounts, saved drafts, exports, GitHub linking and role-based feedback are later milestones.

## License

MIT. See [LICENSE](LICENSE).
