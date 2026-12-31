# Contributing

Start with the database-free demo in [README.md](README.md). Use fictional names and sample documents in tests. Keep student submissions, screenshots of private data, database files, passwords and OAuth tokens out of commits and issue reports.

1. Create a branch for one change. Describe the student problem and the expected result.
2. Run `sh mvnw test` on Linux or macOS, or `.\mvnw.cmd test` in Windows PowerShell.
3. For account, draft or sharing changes, also run the PostgreSQL suite documented in the README using a disposable database.
4. Include tests for the new behavior and describe what you verified in the pull request. For visual changes, include a narrow screen and a desktop example using fictional data.

## Where to start

- [ResumeController](src/main/java/edu/lastavengers/resume/ResumeController.java) handles the homepage and previews. Layout section order is shared with PDF and Word.
- [AtsRubric](src/main/java/edu/lastavengers/resume/AtsRubric.java) defines automated checks. Include passing and failing examples when changing a rule.
- [GalleryController](src/main/java/edu/lastavengers/resume/GalleryController.java) controls publication. Test permission checks and withdrawal whenever changing the gallery.

For a security concern, contact the maintainer privately before posting details. Never include another student's data.
