# Student Résumé Builder

**Last Avengers · Aditya University**

Java web application and project report

## The student problem

A student may have useful coursework and no formal job history. A generic template can bury that evidence. Our application lets students choose a relevant order, describe completed work and see where a job posting asks for skills their résumé does not mention.

Students can browse eight designs without an account. After login they return home, choose a template, enter their program and target role, and preview their work. They can download a plain ATS PDF, a styled PDF or an editable Word file. The site follows the device’s dark theme while the résumé stays on a light page.

![Public template gallery](home.png)

## Main finding

In a fictional Java internship example, the résumé passed 19 of 21 checklist rules but contained only three of the four skills found in the posting. The scores answer different questions. Separate results help students decide whether to fix presentation or build new experience.

---

# System architecture

The browser submits forms to Spring MVC. Spring Security checks the session and protects changes with CSRF tokens. Controllers validate the inputs. Thymeleaf builds the HTML response, and small JavaScript modules handle live previews and approved edits.

![Architecture](architecture.svg)

## Why these tools

| Component | Responsibility |
| --- | --- |
| Java 25 and Spring Boot | Handle requests, validation, scoring and access control |
| PostgreSQL | Store accounts, drafts, optional history and permissions |
| Apache PDFBox and POI | Read uploaded PDF and Word files |
| OpenPDF and POI | Generate downloadable PDF and Word files |
| Docker Compose and Caddy | Separate services and provide HTTPS on a configured host |

## Where private data goes

The Docker reader has no external network and receives the file bytes and format through a private socket. A short-lived Java process limits parsing to 12 seconds and a 128 MB heap. Pasted text can still be checked when the reader is unavailable. The direct Maven demo uses a local worker under the operator’s account and is intended for trusted files.

---

# Database relationships

The users table anchors ownership. A student may create many drafts and save many scores. A score record contains the role, percentages and timestamp. It contains neither the posting nor the résumé body.

![Entity relationship diagram](database.svg)

## A student controls each copy

A draft stores the student’s editable content as JSONB. A public example begins as a separate copy the student prepares and approves. A reviewer must approve that copy before it becomes visible. Withdrawal removes the permission and its review. A student cannot review their own submission.

## Access control

The server gets the account ID from the signed-in identity. A submitted email on a résumé is contact information. It never grants ownership. When deleting a saved score, the database requires both the score ID and the authenticated owner ID to match.

The dashboard lists the newest 20 saved checks. Students can remove an individual result or clear all history, including older results.

---

# Java implementation

## From a form to a result

The UML class diagram shows the main dependencies for a score request. Arrows point from a caller to the component it uses. Each class has a narrow responsibility that can be tested separately.

![UML class diagram](classes.svg)

## Reading the code for the first time

1. Open **ScoreController.java**. The annotation `@PostMapping("/score")` connects a form submission to a Java method. The method requires a role and exactly one input source.
2. In **DocumentReader.java**, the result record groups extracted text, page count and formatting checks. Pasted text skips this step.
3. In **AtsRubric.java**, each applicable rule contributes a label, a pass or fail value and a suggestion. The controller counts passes.
4. In **JobMatch.java**, two lists hold matched and missing terms. The method returns no percentage when the posting has no recognized skill.
5. In **DraftController.java**, a query uses the signed-in student’s ID to retrieve saved scores. The view escapes student-entered values before displaying them.

---

# Interpreting a score

Maya Rao is a fictional applicant for a Java backend internship. Her posting mentions Java, Spring Boot, SQL and Docker. Her résumé mentions the first three.

![Scoring example](match.png)

## How the numbers work

**Checklist score** — 19 × 100 ÷ 21 gives 90 after integer division. PDF uploads can add checks for text size, image resources and edge clearance. A pasted résumé does not provide that formatting evidence.

**Skill coverage** — 3 × 100 ÷ 4 gives 75%. Repeating Java does not earn extra points. The app treats recognized skills equally and cannot determine whether an employer considers one mandatory. The student can also enter exact terms manually.

## What Maya can do

Maya could package her booking service in Docker, run it on a clean machine and document the result. She should add Docker only after doing that work. The application does not invent a fifth project or automatically insert a missing skill.

---

# Verification and limitations

## Functional checks

| Test | Observed outcome |
| --- | --- |
| Save a score without opting in | No history entry was created |
| Request another student’s score deletion | The owner’s record remained |
| Submit a deletion without a CSRF token | The server rejected the request |
| Enter JavaScript for a Java requirement | Java remained missing |
| Enter January to June and May to September | Nine distinct calendar months counted |
| Generate and recheck an ATS PDF | The sample retained its visible skills |

## Local response time

A disposable PostgreSQL database and a loopback server on port 18081 supported the demonstration. After two warmups, a signed-in client sent 30 sequential text checks. Median response time was 16 ms and the 95th percentile was 25 ms. Every response contained the expected 75% result. This small sample excludes uploads, public network latency and simultaneous production traffic.

## Limits and release status

The role dictionary and English proofreading rules are finite. Dates require recognized ranges under Experience. Counting months cannot verify employment, and a checklist cannot predict hiring. Review unusual layouts, credentials and grammar manually.

The deployment rehearsal uses a test inbox and private HTTPS. Public operation needs an authorized host, domain, real SMTP sender and GitHub OAuth credentials. The operator must verify live sign-in, backups and reviewer access before onboarding students.

---

# Viva questions and demonstration

**Why use Java records?**

A record groups related values and generates accessors. JobMatch carries separate lists of matched and missing terms.

**Why keep two scores?**

A document can be easy to parse while missing an important skill. Separate results make the reason visible.

**How do you prevent double counting?**

Each calendar month has one bit in a Java BitSet. Setting an existing bit twice does not increase the number of set bits.

**Why use OAuth?**

A student can authorize the project connection without giving the résumé site their GitHub password. The student chooses which public project to include.

**What protects an uploaded file?**

The application checks size and format, requires login and runs a bounded parser. The deployed Compose configuration also separates the reader from the database and network.

**Why is saving a score optional?**

A student may want feedback without creating a history. Permission to share a résumé is a separate decision.

**What happens with a new skill outside the vocabulary?**

The automatic comparison can miss it. A student can supply the exact term for a separate section-based check.

## Demonstration sequence

Choose a template, enter fictional details, preview and download the ATS PDF. Upload it with the sample posting, explain the two results and open the project suggestion. Save one score by choice, verify the entry in My résumés and remove it.

**Project source**

[github.com/hemanth-13-hub/Student-Resume-Builder](https://github.com/hemanth-13-hub/Student-Resume-Builder)
