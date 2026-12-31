package edu.lastavengers.resume;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.StringJoiner;

import org.apache.poi.xwpf.usermodel.LineSpacingRule;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFRun;

import edu.lastavengers.resume.ResumeChecklist.Check;

/** Only directly specified properties count. Word may inherit other values from styles or themes. */
final class WordFormatting {
    private static final Set<String> FONTS = Set.of("arial", "calibri", "helvetica", "georgia",
        "times new roman", "roboto");

    private static class Rule {
        private boolean observed;
        private boolean passed = true;

        void observe(boolean valid) {
            observed = true;
            passed &= valid;
        }

        void report(List<Check> checks, String label, String suggestion) {
            if (observed) checks.add(new Check(label, passed, suggestion));
        }
    }

    private static boolean hidden(XWPFRun run) {
        return run.isVanish() || "FFFFFF".equalsIgnoreCase(run.getColor());
    }

    static String extract(XWPFDocument doc, List<Check> checks) {
        var families = new Rule();
        var headings = new Rule();
        var body = new Rule();
        var title = new Rule();
        var spacing = new Rule();
        var text = new StringJoiner("\n");
        boolean removed = false;
        boolean inSection = false;
        for (var p : doc.getParagraphs()) {
            var visible = new StringBuilder();
            boolean filtered = false;
            for (var run : p.getRuns()) {
                if (hidden(run)) {
                    filtered = true;
                    if (!run.text().isBlank()) removed = true;
                } else {
                    visible.append(run.text());
                }
            }
            String line = filtered ? visible.toString() : p.getText();
            if (line.isBlank()) continue;
            boolean heading = AtsRubric.isSectionHeading(line.strip());
            if (heading) inSection = true;
            boolean name = !inSection && "Title".equalsIgnoreCase(p.getStyle());
            text.add(("bullet".equals(p.getNumFmt()) ? "• " : "") + line);

            // Fixed heights are in points, so they cannot be compared to a line multiplier.
            if (p.getSpacingLineRule() == LineSpacingRule.AUTO) {
                double lines = p.getSpacingBetween();
                if (lines >= 0) spacing.observe(lines >= 1 && lines <= 1.15);
            }
            for (var run : p.getRuns()) {
                if (hidden(run) || run.text().isBlank()) continue;
                String family = run.getFontFamily();
                if (family != null && !family.isBlank()) {
                    families.observe(FONTS.contains(family.strip().toLowerCase(Locale.ROOT)));
                }
                Double size = run.getFontSizeAsDouble();
                if (size == null) continue;
                if (heading) headings.observe(size >= 14 && size <= 16);
                else if (name) title.observe(size >= 18 && size <= 24);
                else if (inSection) body.observe(size >= 10 && size <= 12);
            }
        }
        families.report(checks, "Explicit fonts", "Use Arial, Calibri, Helvetica, Georgia, Times New Roman or Roboto.");
        title.report(checks, "Word title size", "Use 18–24 pt for the title containing your name.");
        headings.report(checks, "Section heading size", "Set section headings to 14–16 pt.");
        body.report(checks, "Section body size", "Set text inside sections to 10–12 pt.");
        spacing.report(checks, "Line spacing", "Use single spacing or a multiple up to 1.15.");
        if (removed) checks.add(new Check("Hidden or white text", false,
            "Remove hidden or white text. It was excluded from this assessment."));
        return text.toString();
    }
}
