package edu.lastavengers.resume;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import edu.lastavengers.resume.ResumeDocument.Kind;
import edu.lastavengers.resume.ResumeDocument.Line;

// Offer only wording and formatting changes grounded in the student's original text.
final class ResumeReview {
    record Edit(String before, String after, boolean proofreading) {}

    private static final Pattern ACTION = Pattern.compile(
        "(?i)^(I |We )(built|designed|implemented|developed|led|created|managed|conducted|analysed|analyzed|organized|assisted|tested|wrote|optimized|improved|taught|coordinated|supported|prepared|reviewed|presented|surveyed)\\b");
    private static final Pattern SECTION = Pattern.compile(
        "(?i)^(contact information|summary|professional summary|skills|technical skills|experience|work experience|projects|education|certifications|achievements):?$");

    static List<Edit> suggestions(String text) {
        var edits = new LinkedHashSet<Edit>();
        for (String original : text.lines().toList()) {
            String line = Proofreader.suggest(original.strip());
            String revised = switch (line.toLowerCase(Locale.ROOT).replaceFirst(":$", "")) {
                case "my journey", "employment history", "professional experience" -> "Experience";
                case "tech stack arsenal", "tech stack", "technical expertise" -> "Technical Skills";
                case "what i bring", "about me", "career profile" -> "Summary";
                case "academic background", "educational qualifications" -> "Education";
                case "personal projects", "academic projects" -> "Projects";
                default -> reviseBullet(line);
            };
            if (!original.strip().equals(revised)) edits.add(new Edit(original, revised, !original.strip().equals(line)));
            if (edits.size() == 20) break;
        }
        return List.copyOf(edits);
    }

    private static String reviseBullet(String line) {
        String body = line.replaceFirst("^[•▪●◦✓✔→★*–—-]\\s+", "");
        var verb = ACTION.matcher(body);
        if (verb.find()) {
            String action = verb.group(2);
            return "• " + Character.toUpperCase(action.charAt(0)) + action.substring(1) + body.substring(verb.end());
        }
        if (body.equals(line) || line.startsWith("▪")) return line;
        return "• " + body;
    }

    static ResumeDocument document(String text) {
        List<Line> lines = new ArrayList<>();
        for (String line : text.lines().toList()) {
            if (line.isBlank()) continue;
            Kind kind = SECTION.matcher(line.strip()).matches() ? Kind.SECTION
                : lines.isEmpty() && line.length() < 90 ? Kind.NAME : Kind.BODY;
            lines.add(new Line(kind, line));
        }
        return new ResumeDocument(ResumeController.Layout.CLASSIC, lines);
    }
}
