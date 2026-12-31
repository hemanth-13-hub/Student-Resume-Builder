package edu.lastavengers.resume;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// Shared by pasted text and the full preview. Scoring does not need an account or a database.
final class ResumeChecklist {
    record Check(String label, boolean passed, String suggestion) {}

    private static final Pattern EMAIL = Pattern.compile("\\S{1,64}@\\S{1,255}\\.\\S+");
    private static final Pattern CONTACT = Pattern.compile("(?i)(?<!\\S)(?:\\S*@\\S*|(?:https?://|www\\.)\\S+)");
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N}\\p{M}]*(?:\\+\\+|#)?");

    // Preserve C++ and C# while treating punctuation and line breaks as word separators.
    static String words(String text) {
        return WORD.matcher(text.toLowerCase(Locale.ROOT)).results()
            .map(match -> match.group()).collect(Collectors.joining(" "));
    }

    static List<Check> evaluate(String resume, String role) {
        String title = words(role);
        String body = CONTACT.matcher(resume).replaceAll(" ").lines()
            .map(ResumeChecklist::words)
            .filter(line -> !line.isEmpty() && !line.equals(title))
            .collect(Collectors.joining(" "));
        // A pasted résumé may have lost the line breaks around its target role.
        if (title.contains(" ")) {
            body = body.replaceAll("(?<!\\S)" + Pattern.quote(title) + "(?!\\S)", " ");
        }

        List<Check> checks = new ArrayList<>();
        checks.add(new Check("Contact email", EMAIL.matcher(resume).find(), "Include a professional email address."));
        checks.add(new Check("Education", contains(body, "\\b(education|degree|university|college|qualification)\\b"),
            "Add an Education section with your program and institution."));
        checks.add(new Check("Skills", contains(body, "\\b(skills?|competencies|tools|technologies)\\b"),
            "List skills you can demonstrate for this role."));
        checks.add(new Check("Practical experience", contains(body, "\\b(projects?|experience|internships?|rotations?|placements?|research)\\b"),
            "Describe a project, placement or internship and your contribution."));

        RoleGuide guide = RoleGuide.forTitle(title);
        if (!guide.terms().isEmpty()) {
            // Spaces on both sides keep short terms like Java from matching JavaScript.
            String padded = " " + body + " ";
            boolean match = guide.terms().stream().anyMatch(term -> padded.contains(" " + term + " "));
            checks.add(new Check("Role keywords", match, guide.suggestion()));
        }
        return List.copyOf(checks);
    }

    private static boolean contains(String text, String regex) {
        return Pattern.compile(regex).matcher(text).find();
    }
}
