package edu.lastavengers.resume;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import edu.lastavengers.resume.ResumeController.Layout;

// Only printable information belongs here. Both file formats read the same ordered lines.
record ResumeDocument(Layout layout, List<Line> lines) {
    enum Kind { NAME, ROLE, CONTACT, SECTION, TITLE, BODY, LINK }

    record Part(String text, String link) {
        Part(String text) {
            this(text, null);
        }
    }

    record Line(Kind kind, List<Part> parts) {
        Line(Kind kind, String text) {
            this(kind, List.of(new Part(text)));
        }

        int spaceBefore() {
            return switch (kind) {
                case NAME -> 0;
                case SECTION -> 13;
                case TITLE -> 6;
                case CONTACT -> 4;
                default -> 2;
            };
        }
    }

    static ResumeDocument from(ResumeDraft draft, Layout layout) {
        var lines = new ArrayList<Line>();
        lines.add(new Line(Kind.NAME, draft.name()));
        lines.add(new Line(Kind.ROLE, draft.role()));
        String contact = Stream.of(draft.email(), draft.phone(), draft.location())
            .filter(draft::present).collect(Collectors.joining("   ·   "));
        var contacts = new ArrayList<Part>();
        if (!contact.isEmpty()) contacts.add(new Part(contact));
        if (draft.present(draft.linkedin())) contacts.add(new Part(layout.isProfessional() ? draft.linkedin() : "LinkedIn", draft.linkedin()));
        if (draft.present(draft.portfolio())) contacts.add(new Part(layout.isProfessional() ? draft.portfolio() : "Portfolio", draft.portfolio()));
        if (draft.validGithub()) contacts.add(new Part(draft.github(), draft.github()));
        if (!contacts.isEmpty()) lines.add(new Line(Kind.CONTACT, contacts));

        if (draft.present(draft.summary())) {
            lines.add(new Line(Kind.SECTION, "Summary"));
            lines.add(new Line(Kind.BODY, draft.summary()));
        }
        for (String section : layout.getSections()) {
            var content = new ArrayList<Line>();
            switch (section) {
                case "Education" -> {
                    content.add(new Line(Kind.TITLE, draft.college()));
                    content.add(new Line(Kind.BODY, draft.educationLine()));
                    entries(content, draft.education());
                }
                case "Skills" -> {
                    if (draft.present(draft.technicalSkills())) {
                        content.add(new Line(Kind.BODY, "Technical skills · " + draft.technicalSkills()));
                    }
                    if (draft.present(draft.softSkills())) {
                        content.add(new Line(Kind.BODY, "Soft skills · " + draft.softSkills()));
                    }
                }
                case "Projects" -> entries(content, draft.projects());
                case "Experience" -> {
                    add(content, Kind.BODY, draft.experience());
                    entries(content, draft.jobs());
                }
                case "Certifications" -> entries(content, draft.certificates());
                case "Achievements" -> add(content, Kind.BODY, draft.achievements());
            }
            if (!content.isEmpty()) {
                lines.add(new Line(Kind.SECTION, section));
                lines.addAll(content);
            }
        }
        return new ResumeDocument(layout, lines);
    }

    private static void entries(List<Line> lines, List<ResumeDraft.Entry> entries) {
        for (var entry : entries) {
            add(lines, Kind.TITLE, entry.title());
            add(lines, Kind.BODY, entry.subtitle());
            add(lines, Kind.BODY, entry.description());
            if (entry.link() != null && !entry.link().isBlank()) {
                lines.add(new Line(Kind.LINK, List.of(new Part(entry.link(), entry.link()))));
            }
        }
    }

    private static void add(List<Line> lines, Kind kind, String value) {
        if (value != null && !value.isBlank()) lines.add(new Line(kind, value));
    }

    String accent() {
        return switch (layout) {
            case CLASSIC -> "356446";
            case MODERN -> "35548A";
            case EDITORIAL -> "923C3F";
            case ENGINEERING -> "20334A";
            case CLINICAL -> "183C38";
            case BUSINESS -> "392C32";
            case RESEARCH -> "473360";
            case PORTFOLIO -> "803621";
        };
    }

    String color(Kind kind) {
        if (kind == Kind.SECTION || kind == Kind.ROLE || kind == Kind.LINK) return accent();
        return switch (layout) {
            case CLASSIC -> "183E34";
            case MODERN -> "253751";
            case EDITORIAL -> "512D36";
            case ENGINEERING, CLINICAL, BUSINESS, RESEARCH, PORTFOLIO -> "23282D";
        };
    }

    int size(Kind kind) {
        return switch (kind) {
            case NAME -> layout.isProfessional() ? 23 : 26;
            case ROLE -> 14;
            case SECTION -> layout.isProfessional() ? 14 : layout == Layout.EDITORIAL ? 15 : 11;
            case CONTACT, LINK -> 10;
            default -> 11;
        };
    }

    boolean centered(Kind kind) {
        return (layout == Layout.EDITORIAL || layout == Layout.BUSINESS)
            && (kind == Kind.NAME || kind == Kind.ROLE || kind == Kind.CONTACT);
    }

    boolean serif(Kind kind) {
        return layout == Layout.EDITORIAL || layout == Layout.CLINICAL
            || (layout == Layout.RESEARCH && kind != Kind.SECTION)
            || (layout == Layout.BUSINESS && (kind == Kind.NAME || kind == Kind.SECTION || kind == Kind.ROLE))
            || (layout == Layout.CLASSIC && kind == Kind.NAME);
    }

    boolean bold(Kind kind) {
        return kind == Kind.TITLE || (kind == Kind.NAME && (layout == Layout.MODERN || layout == Layout.ENGINEERING || layout == Layout.CLINICAL || layout == Layout.PORTFOLIO))
            || (kind == Kind.SECTION && layout != Layout.EDITORIAL);
    }

    boolean italic(Kind kind) {
        return (kind == Kind.SECTION && layout == Layout.EDITORIAL)
            || (kind == Kind.ROLE && (layout == Layout.CLINICAL || layout == Layout.BUSINESS));
    }

    String text(Kind kind, Part part) {
        String text = part.text().replace("\r\n", "\n").replace('\r', '\n').replace("\t", "    ");
        return kind == Kind.SECTION && layout != Layout.EDITORIAL && layout != Layout.CLINICAL
            ? text.toUpperCase(Locale.ROOT) : text;
    }
}
