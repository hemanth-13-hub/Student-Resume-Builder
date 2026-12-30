# Student Résumé Builder

A Java web project by Last Avengers at Aditya University. This first milestone lets visitors browse the Academic Classic template and lets a signed-in demo student create a résumé preview. The app runs on your own computer. Form entries last only for the request.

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

Open <http://127.0.0.1:8080>. Choose **Use this template**, enter the username **student**, and copy the password printed after **Using generated security password** in your terminal. Spring generates a fresh demo password each time the application starts. Press Ctrl+C in the terminal to stop it.

## Follow a single request

1. **Start Java.** The JVM calls the main method in `ResumeApplication.java`. Spring Boot starts the local web server.
2. **Browse.** When the browser requests `/`, the gallery method in `ResumeController.java` selects `gallery.html`. Its sample résumé is visible to every visitor.
3. **Sign in.** The template link requests `/builder`. The access rules in `WebSecurity.java` require sign-in before the controller opens the form.
4. **Describe your work.** Enter your name, college, degree and target role. The program field accepts a suggestion or your own text. Specialization and experience are optional. For experience, describe your contribution to a project, placement or other activity.
5. **Preview.** Submitting the form sends a POST request to `/preview`. Spring binds the values to a Java `Draft` record. The controller checks required fields and passes the record to Thymeleaf, which places the values in `preview.html`.

This milestone uses one local demo account. Individual accounts, saved drafts, exports, GitHub linking and role-based feedback are later milestones.

## License

MIT. See [LICENSE](LICENSE).
