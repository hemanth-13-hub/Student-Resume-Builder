package edu.lastavengers.resume;

import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import jakarta.validation.constraints.Email;

public record ResumeDraft(
        String name, @Email String email, String phone, String location,
        String linkedin, String portfolio, String github, String summary, String college, String program,
        String specialization, String role, String graduation, String cgpa,
        String technicalSkills, String softSkills, String experience, String achievements,
        List<Entry> education, List<Entry> projects, List<Entry> jobs, List<Entry> certificates) {

    // Optional sections start with one blank row so the form also works without JavaScript.
    public ResumeDraft {
        education = rows(education);
        projects = rows(projects);
        jobs = rows(jobs);
        certificates = rows(certificates);
    }

    private static List<Entry> rows(List<Entry> entries) {
        if (entries == null || entries.isEmpty()) {
            return List.of(new Entry("", "", "", ""));
        }
        return entries.stream().filter(Objects::nonNull).toList();
    }

    public record Entry(String title, String subtitle, String description, String link) {
        public boolean filled() {
            return Stream.of(title, subtitle, description, link)
                .anyMatch(value -> value != null && !value.isBlank());
        }
    }

    boolean complete() {
        return present(name) && present(college) && present(program) && present(role);
    }

    public boolean present(String value) {
        return value != null && !value.isBlank();
    }

    public String educationLine() {
        return Stream.of(program, specialization, graduation, present(cgpa) ? "CGPA " + cgpa : null)
            .filter(this::present)
            .collect(java.util.stream.Collectors.joining(" · "));
    }

    public List<Entry> filledRows(List<Entry> entries) {
        return entries.stream().filter(Entry::filled).toList();
    }

    public boolean validLink(String value) {
        if (!present(value)) {
            return false;
        }
        try {
            URI uri = URI.create(value);
            return ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                && uri.getHost() != null && uri.getUserInfo() == null;
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    public boolean validGithub() {
        return present(github) && github.matches("(?i)https://github[.]com/[a-z0-9](?:[a-z0-9-]{0,37}[a-z0-9])?/?");
    }

    boolean linksValid() {
        if (present(github) && !validGithub()) return false;
        return Stream.concat(Stream.of(linkedin, portfolio),
                Stream.of(education, projects, jobs, certificates).flatMap(List::stream).map(Entry::link))
            .filter(this::present)
            .allMatch(this::validLink);
    }
}
