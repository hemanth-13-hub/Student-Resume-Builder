package edu.lastavengers.resume;

import java.util.Collection;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class ResumeChecklistTest {
    @Test
    void everySuggestedTitleHasGuidanceAndCannotPassByItself() {
        var titles = ProgramCatalog.suggestions().values().stream()
            .flatMap(program -> program.values().stream())
            .flatMap(Collection::stream).distinct().toList();
        assertFalse(titles.isEmpty());
        for (String title : titles) {
            var checks = ResumeChecklist.evaluate(title, title);
            assertEquals(5, checks.size(), title);
            assertFalse(checks.stream().anyMatch(ResumeChecklist.Check::passed), title);
            assertFalse(checks.getLast().suggestion().startsWith("Where accurate"), title);
            var guide = RoleGuide.forTitle(ResumeChecklist.words(title));
            for (String term : guide.terms()) {
                assertTrue(roleMatch(title, "Projects: " + term), title + " / " + term);
            }
        }
    }

    @ParameterizedTest
    @CsvSource({
        "Java Backend Intern, Built a Spring-Boot service",
        "Data Analyst Intern, Compared results in Power BI",
        "Mechanical Design Intern, Modelled the part in SolidWorks",
        "Market Research Intern, Surveyed students about buying habits",
        "Clinical Research Assistant, Supported data collection",
        "Nursing Intern, Completed a supervised clinical rotation",
        "Legal Intern, Prepared a case brief",
        "Teaching Assistant, Planned a lesson",
        "Software Engineer, Developed a C++ application"
    })
    void acceptsRelevantWorkWithoutRepeatingTitle(String title, String work) {
        assertTrue(roleMatch(title, work));
    }

    @Test
    void changingTheRoleChangesTheResult() {
        String work = "Conducted a customer survey.";
        assertTrue(roleMatch("Market Research Intern", work));
        assertFalse(roleMatch("Java Backend Intern", work));
    }

    @Test
    void ignoresContactDetailsAndRequiresWholeWords() {
        String text = "JAVA Backend   Intern\njava@example.org https://github.com/java/hibernate\n"
            + "Skills: JavaScript. Projects: Spring festival.";
        var checks = ResumeChecklist.evaluate(text, "  Java Backend Intern ");
        assertTrue(checks.getFirst().passed());
        assertFalse(checks.getLast().passed());
        assertTrue(checks.getLast().suggestion().contains("Spring Boot"));
        assertFalse(roleMatch("Data Analyst Intern", "Built an excellent NoSQL database"));
        assertFalse(roleMatch("Market Research Intern", "Rao MARKET RESEARCH INTERN Education"));
    }

    @Test
    void handlesCustomTitlesAndDoesNotAddAnImpossibleCheck() {
        assertTrue(roleMatch("Marine Biology Intern", "Projects in marine conservation"));
        assertTrue(roleMatch("Translator", "Translator\nWorked as a translator for a local festival."));
        assertFalse(roleMatch("Translator", "Translator\nEducation"));
        assertEquals(4, ResumeChecklist.evaluate("Education", "Intern").size());
        assertEquals(4, ResumeChecklist.evaluate("Education", "...").size());
    }

    private boolean roleMatch(String title, String text) {
        var check = ResumeChecklist.evaluate(text, title).getLast();
        assertEquals("Role keywords", check.label());
        return check.passed();
    }
}
