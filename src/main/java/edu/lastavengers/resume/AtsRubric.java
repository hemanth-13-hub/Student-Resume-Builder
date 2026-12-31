package edu.lastavengers.resume;

import java.util.*;
import java.util.regex.Pattern;
import edu.lastavengers.resume.ResumeChecklist.Check;

/** Only applicable, observable checks enter the denominator. */
final class AtsRubric {
    private static final Pattern HEADING = Pattern.compile(
        "(?i)^(contact information|(?:professional )?summary|(?:technical )?skills|(?:work )?experience|projects|education|certifications):?$");
    private static final Pattern BULLET = Pattern.compile("^[•▪●◦✓✔→★*–—-]\\s*");
    private static final Pattern VERB = Pattern.compile(
        "(?i)^(built|build|led|lead|wrote|write|taught|teach|ran|run|grew|won|made|drove|gave|sold|developed|"
        + "(?:design|implement|launch|support|mentor|train|test|conduct|research|survey|assist|present|deliver|report|audit|monitor|review|deploy|publish|perform)(?:ed)?|"
        + "(?:optimize|optimise|manage|coordinate|create|analyze|analyse|increase|reduce|improve|organize|organise|collaborate|evaluate|automate|resolve|prepare|provide|save|achieve)d?)\\b");
    private static final String MONTH = "(?:January|February|March|April|May|June|July|August|September|October|November|December)";
    private static final Pattern DATE = Pattern.compile("(?i)\\b(?:(0[1-9]|1[0-2])/|(" + MONTH + ") )?((?:19|20)\\d{2})\\b");

    static boolean isSectionHeading(String text) {
        return HEADING.matcher(text).matches() || text.equalsIgnoreCase("Achievements");
    }

    static List<Check> assess(String text, String role, String hard, String soft,
                              boolean experienced, DocumentReader.Result file) {
        var checks = new ArrayList<Check>();
        if (file != null) {
            checks.addAll(file.checks());
            if (file.pages() > 0) checks.add(new Check("Page count", experienced || file.pages() == 1,
                "Keep the résumé to one page for up to five years of experience."));
        }
        var lines = text.lines().map(String::strip).filter(s -> !s.isEmpty()).toList();
        Map<String,String> parts = new LinkedHashMap<>();
        String section = "top";
        var buffer = new StringBuilder();
        for (String line : lines) {
            var heading = HEADING.matcher(line);
            if (heading.matches()) {
                parts.put(section, buffer.toString());
                buffer.setLength(0);
                section = heading.group(1).toLowerCase(Locale.ROOT).replaceFirst("^(professional|technical|work) ", "");
            } else {
                buffer.append(line).append('\n');
            }
        }
        parts.put(section, buffer.toString());
        String top = parts.get("top") + parts.getOrDefault("contact information", "");
        String intro = String.join("\n", top.lines().limit(6).toList());
        String education = parts.getOrDefault("education", "");
        var basic = ResumeChecklist.evaluate(text, role);
        checks.add(new Check("Contact email", find(intro, "\\S{1,64}@\\S{1,255}\\.\\S+"),
            "Put a professional email address with your contact details at the top."));
        checks.add(new Check("Phone", find(intro, "(?<!\\d)\\+?\\d(?:[ ().-]{0,3}\\d){6,14}(?!\\d)"), "Include your phone number near your name."));
        checks.add(new Check("Name", intro.lines().limit(3).anyMatch(s -> !s.equalsIgnoreCase(role.strip())
            && s.matches("[\\p{L}\\p{M}.'’\\-]+(?: +[\\p{L}\\p{M}.'’\\-]+){1,6}")),
            "Place your full name on its own line near the top."));
        for (String label : List.of("Summary", "Skills", "Education")) {
            checks.add(new Check(label, !parts.getOrDefault(label.toLowerCase(Locale.ROOT), "").isBlank(),
                "Use a standard " + label + " heading on its own line and add the relevant details."));
        }
        checks.add(new Check("Experience or projects", !parts.getOrDefault("experience", "").isBlank()
            || !parts.getOrDefault("projects", "").isBlank(), "Use Experience or Projects for work you actually completed."));
        checks.add(new Check("Target title", count(intro + "\n" + parts.getOrDefault("summary", ""), role.strip()) > 0,
            "Include the exact target title in your headline or summary."));
        if (basic.size() == 5) checks.add(basic.getLast());
        matchSkills(checks, parts, "Hard skills", hard);
        matchSkills(checks, parts, "Soft skills", soft);
        if (find(text, "(?i)\\b(linkedin|github|portfolio)\\b")) {
            boolean visible = (!find(text, "(?i)\\blinkedin\\b") || find(text, "(?i)https?://(?:www\\.)?linkedin\\.com/\\S+"))
                && (!find(text, "(?i)\\bgithub\\b") || find(text, "(?i)https?://(?:www\\.)?github\\.com/\\S+"))
                && (!find(text, "(?i)\\bportfolio\\b") || find(text, "(?i)https?://\\S+"));
            checks.add(new Check("Visible profile URLs", visible, "Show full https:// URLs for the profiles you mention."));
        }
        Map<String,String> abbreviations = Map.of("AWS", "Amazon Web Services", "NLP", "Natural Language Processing",
            "ML", "Machine Learning", "AI", "Artificial Intelligence", "SQL", "Structured Query Language");
        List<String> pairs = new ArrayList<>();
        for (String key : new TreeSet<>(abbreviations.keySet())) {
            String full = abbreviations.get(key);
            if (count(hard, key) + count(hard, full) > 0 && (count(text, key) == 0 || count(text, full) == 0)) {
                pairs.add(full + " (" + key + ")");
            }
        }
        if (abbreviations.entrySet().stream().anyMatch(e -> count(hard, e.getKey()) + count(hard, e.getValue()) > 0)) {
            checks.add(new Check("Acronyms and full forms", pairs.isEmpty(), "If relevant, include both forms of " + String.join(", ", pairs) + "."));
        }
        checks.add(new Check("Professional voice", !find(text, "(?i)\\b(i|me|my|we)\\b"), "Remove first-person pronouns such as I, me, my and we."));

        var bullets = lines.stream().filter(s -> BULLET.matcher(s).find()).toList();
        if (!bullets.isEmpty()) {
            checks.add(new Check("Bullet style", bullets.stream().allMatch(s -> s.startsWith("•") || s.startsWith("▪")),
                "Use • or ▪ for each bullet."));
            long verbs = bullets.stream().map(s -> BULLET.matcher(s).replaceFirst("")).filter(s -> VERB.matcher(s).find()).count();
            checks.add(new Check("Action verbs", verbs == bullets.size(), verbs + " of " + bullets.size()
                + " bullets start with a recognized verb. Begin with a verb such as Built, Designed or Led."));
            long metrics = bullets.stream().filter(s -> find(DATE.matcher(s).replaceAll(""), "\\d")).count();
            checks.add(new Check("Measurable results", metrics * 2 >= bullets.size(), metrics + " of " + bullets.size()
                + " bullets contain a number. Aim for 50–70% with genuine figures such as time saved or people served."));
        } else {
            checks.add(new Check("Achievement bullets", false, "Use • or ▪ to describe your contributions with action verbs and measurable outcomes."));
        }
        var styles = new HashSet<String>();
        var dates = DATE.matcher(text);
        while (dates.find()) styles.add(dates.group(1) != null ? "numeric" : dates.group(2) != null ? "month" : "year");
        checks.add(new Check("Consistent dates", styles.size() == 1 && !styles.contains("year"),
            "Use either MM/YYYY or full Month YYYY consistently, including graduation."));
        for (String key : List.of("experience", "education", "projects")) {
            List<Integer> starts = new ArrayList<>();
            for (String line : parts.getOrDefault(key, "").lines().toList()) {
                var date = DATE.matcher(line);
                if (date.find() && (date.group(1) != null || date.group(2) != null)) {
                    int month = date.group(1) != null ? Integer.parseInt(date.group(1))
                        : java.time.Month.valueOf(date.group(2).toUpperCase(Locale.ROOT)).getValue();
                    starts.add(Integer.parseInt(date.group(3)) * 12 + month);
                }
            }
            if (starts.size() > 1) checks.add(new Check("Date order in " + key,
                starts.equals(starts.stream().sorted(Comparator.reverseOrder()).toList()),
                "Check that entries run newest first. This compares the first date on each dated line."));
        }
        checks.add(new Check("Degree name", find(education, "(?i)\\b(bachelor|master|doctor|diploma|associate|doctorate)\\b"),
            "Write out the degree name and add the abbreviation if space allows."));
        checks.add(new Check("Institution", find(education, "(?i)\\b(university|college|institute|school|academy|polytechnic)\\b"),
            "Include your institution’s official name under Education."));
        var graduation = DATE.matcher(education);
        checks.add(new Check("Graduation date", graduation.results().anyMatch(m -> m.group(1) != null || m.group(2) != null),
            "Include your graduation month and year or expected graduation date."));
        return checks;
    }

    private static void matchSkills(List<Check> checks, Map<String,String> parts, String label, String input) {
        var terms = Arrays.stream(input.split("[,;\\n]")).map(String::strip).filter(t -> !t.isEmpty())
            .map(t -> t.toLowerCase(Locale.ROOT)).distinct().toList();
        if (terms.isEmpty()) return;
        if (terms.size() > 20 || terms.stream().anyMatch(t -> t.length() > 100)) {
            throw new IllegalArgumentException("Use up to 20 terms per skill list, each up to 100 characters.");
        }
        List<String> missing = new ArrayList<>(), frequency = new ArrayList<>();
        for (String term : terms) {
            int total = 0, sections = 0;
            for (String key : List.of("summary", "skills", "experience", "projects")) {
                int hits = count(parts.getOrDefault(key, ""), term);
                total += hits;
                if (hits > 0) sections++;
            }
            if (total == 0) missing.add(term);
            if (total < 2 || total > 3 || sections < 2) frequency.add(term + " (" + total + ")");
        }
        checks.add(new Check(label, missing.isEmpty(), "Missing exact terms in the relevant sections — " + String.join(", ", missing) + ". Include only skills you have."));
        checks.add(new Check(label + " in context", frequency.isEmpty(), "Review these counts — " + String.join(", ", frequency)
            + ". Aim for two or three natural uses across at least two sections. Avoid stuffing."));
    }

    private static int count(String text, String term) {
        return (int) Pattern.compile("(?<![\\p{L}\\p{N}+#])" + Pattern.quote(term) + "(?![\\p{L}\\p{N}+#])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(text).results().count();
    }

    private static boolean find(String text, String regex) {
        return Pattern.compile(regex).matcher(text).find();
    }
}
