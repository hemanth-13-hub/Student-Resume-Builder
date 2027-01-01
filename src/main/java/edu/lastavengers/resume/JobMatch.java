package edu.lastavengers.resume;

import java.time.Month;
import java.time.YearMonth;
import java.util.*;
import java.util.regex.Pattern;

/** Compare distinct terms, never repeated occurrences. Do not retain either input. */
record JobMatch(List<String> matched, List<String> missing) {
    private static final Map<String, String> SKILLS = catalog();
    private static Map<String, String> catalog() {
        Map<String, String> terms = new LinkedHashMap<>();
        for (String skill : ("Java|JavaScript|TypeScript|C++|C#|Python|SQL|Excel|Power BI|Tableau|AWS|Azure|GCP|"
                + "React|Node.js|Spring Boot|Git|Docker|Kubernetes|Linux|HTML|CSS|PostgreSQL|MySQL|MongoDB|"
                + "REST API|JUnit|Agile|Scrum|Machine Learning|Data Analysis|AutoCAD|MATLAB|Figma|Photoshop|"
                + "Financial Modeling|Budgeting|Accounting|Market Research|SEO|Salesforce|Project Management|"
                + "Patient Care|Clinical Research|Patient Safety|Medical Terminology|Public Health|Biostatistics|"
                + "Communication|Teamwork|Leadership|Problem Solving|Time Management|Critical Thinking|"
                + "Stakeholder Management|Cross-functional Collaboration|Collaboration|Presentation Skills").split("\\|")) {
            terms.put(ResumeChecklist.words(skill), skill);
        }
        ProgramCatalog.suggestions().values().stream().flatMap(map -> map.values().stream())
            .flatMap(List::stream).distinct().map(ResumeChecklist::words).map(RoleGuide::forTitle)
            .flatMap(guide -> guide.terms().stream()).filter(term -> term.length() > 2)
            .forEach(term -> terms.putIfAbsent(ResumeChecklist.words(term), term));
        for (String broad : List.of("model", "models", "case", "data", "study", "research", "project", "projects",
                "design", "report", "reports", "team", "analysis", "support", "patient", "patients")) terms.remove(broad);
        return Map.copyOf(terms);
    }

    private static final Pattern LINK = Pattern.compile("(?i)(?:https?://|www\\.)\\S+");
    private static String normalized(String input) {
        var words = new StringJoiner(" ", " ", " ");
        for (String token : input.split("\\s+")) {
            if (!token.contains("@") && !LINK.matcher(token).matches()) words.add(token);
        }
        return " " + ResumeChecklist.words(words.toString()) + " ";
    }

    static JobMatch compare(String job, String resume) {
        String wanted = normalized(job);
        String offered = normalized(resume);
        List<String> matched = new ArrayList<>(), missing = new ArrayList<>();
        var keys = SKILLS.keySet().stream().filter(key -> !key.isBlank() && wanted.contains(" " + key + " "))
            .sorted(Comparator.comparingInt(String::length).reversed().thenComparing(String::compareTo)).toList();
        for (String key : keys) {
            if (keys.stream().anyMatch(longer -> longer.length() > key.length()
                    && (" " + longer + " ").contains(" " + key + " "))) continue;
            (offered.contains(" " + key + " ") ? matched : missing).add(SKILLS.get(key));
        }
        return new JobMatch(matched, missing);
    }

    public int total() { return matched.size() + missing.size(); }
    public Integer percent() { return total() == 0 ? null : matched.size() * 100 / total(); }

    static String project(String role) {
        String title = ResumeChecklist.words(role);
        if (title.matches(".*(java|backend|software|developer|web |full stack).*"))
            return "Build a campus equipment booking service. Prevent double bookings and demonstrate the conflict with a test.";
        if (title.matches(".*(clinical|medical|nurs|health|pharm|hospital).*"))
            return "Use fictional appointment records to study waiting times. Compare two scheduling approaches without using patient information.";
        if (title.matches(".*(financ|account|tax|bank|investment).*"))
            return "Build a budget for a fictional college festival. Compare planned and actual costs and explain the largest variance.";
        if (title.matches(".*(marketing|market research|business|sales|operations|hr ).*"))
            return "Plan a campus event campaign. Compare two outreach channels using sample registrations and cost per signup.";
        if (title.matches(".*(data|machine learning|statistic|analyst).*"))
            return "Clean a public transport dataset, chart delays by route and document how you handled missing observations.";
        if (title.matches(".*(mechanical|manufacturing|thermal|civil|structural|architect).*"))
            return "Design two versions of a bicycle stand. Compare materials, capacity and estimated cost in a drawing and calculation sheet.";
        if (title.matches(".*(embedded|electrical|electronic|vlsi).*"))
            return "Simulate a classroom lighting controller and compare power use under two occupancy schedules.";
        if (title.matches(".*(legal|law|compliance).*"))
            return "Compare two public privacy notices and prepare a short checklist explaining the differences.";
        return "Create a small case study for " + role + ". Choose a realistic task, compare two approaches and explain the outcome with evidence.";
    }

    private static final String DATE = "(?:0[1-9]|1[0-2])/(?:19|20)\\d{2}|(?:January|February|March|April|May|June|July|August|September|October|November|December) (?:19|20)\\d{2}";
    private static final Pattern RANGE = Pattern.compile("(?i)\\b(" + DATE + ")\\s*(?:[-–—]|\\bto\\b)\\s*(present|" + DATE + ")\\b");
    private static int month(String date, YearMonth now) {
        if (date.equalsIgnoreCase("present")) return now.getYear() * 12 + now.getMonthValue();
        int m = date.contains("/") ? Integer.parseInt(date.substring(0, 2))
            : Month.valueOf(date.substring(0, date.indexOf(' ')).toUpperCase(Locale.ROOT)).getValue();
        return Integer.parseInt(date.substring(date.length() - 4)) * 12 + m;
    }

    static int months(String resume, YearMonth now) {
        BitSet covered = new BitSet();
        boolean work = false;
        for (String line : resume.lines().map(String::strip).toList()) {
            if (AtsRubric.isSectionHeading(line)) work = line.matches("(?i)(work )?experience:?");
            if (!work) continue;
            var ranges = RANGE.matcher(line);
            while (ranges.find()) {
                int start = month(ranges.group(1), now), end = month(ranges.group(2), now);
                if (start <= end && end <= month("present", now)) covered.set(start, end + 1);
            }
        }
        return covered.cardinality();
    }
}
