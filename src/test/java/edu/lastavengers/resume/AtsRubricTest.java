package edu.lastavengers.resume;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AtsRubricTest {
    private boolean passed(List<ResumeChecklist.Check> checks, String label) {
        return checks.stream().filter(c -> c.label().equals(label)).findFirst().orElseThrow().passed();
    }

    @Test
    void exactTermsMustAppearNaturallyAcrossSections() {
        String text = "Summary\nAmazon Web Services (AWS) and Agile\nSkills\nAWS, Agile, C++, NoSQL\n"
            + "Projects\n• Built a C++ app for 20 users\n• Designed a site";
        var checks = AtsRubric.assess(text, "Developer", "AWS, C++", "Agile", false, null);
        for (String label : List.of("Hard skills", "Hard skills in context", "Soft skills", "Soft skills in context",
                "Action verbs", "Measurable results", "Acronyms and full forms")) assertTrue(passed(checks, label), label);
        var missing = AtsRubric.assess(text, "Developer", "SQL", "manage", false, null);
        assertFalse(passed(missing, "Hard skills"));
        assertFalse(passed(missing, "Soft skills"));
        var repeated = AtsRubric.assess("Skills\nAWS AWS AWS AWS", "Developer", "AWS", "", false, null);
        assertFalse(passed(repeated, "Hard skills in context"));
        assertFalse(passed(repeated, "Acronyms and full forms"));
    }

    @Test
    void pageLimitDatesAndBulletRules() {
        String text = "Experience\n03/2023 – 05/2023\n→ I did a project\nMay 2024 – Present";
        var file = new DocumentReader.Result(text, 2, List.of());
        var checks = AtsRubric.assess(text, "Developer", "", "", false, file);
        for (String label : List.of("Page count", "Consistent dates", "Date order in experience", "Bullet style",
                "Professional voice", "Measurable results", "Action verbs")) assertFalse(passed(checks, label), label);
        assertTrue(passed(AtsRubric.assess(text, "Developer", "", "", true, file), "Page count"));
    }
}
