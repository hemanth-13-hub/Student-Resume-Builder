package edu.lastavengers.resume;

import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JobMatchTest {
    @Test void ignoresRepetitionAndLinksAndDistinguishesLanguages() {
        var result = JobMatch.compare("Java, Java, C++, C#, SQL", "JavaScript C++ C# https://example.org/SQL");
        assertEquals(50, result.percent());
        assertTrue(result.missing().contains("Java"));
        assertNull(JobMatch.compare("Unrecognized posting", "Java").percent());
        assertEquals(100, JobMatch.compare("patient care and teamwork", "Teamwork and patient care").percent());
    }
    @Test void countsOnlyUniqueMonthsInRecognizedExperienceRanges() {
        String input = "Work Experience\n01/2024 – 06/2024\nMay 2024 to Present\nProjects\n01/2020 - 01/2021";
        assertEquals(9, JobMatch.months(input, YearMonth.of(2024, 9)));
        assertEquals(0, JobMatch.months("Experience\n12/2025 - 10/2023", YearMonth.of(2024, 9)));
    }
    @Test void ideasRespectDifferentDisciplines() {
        assertTrue(JobMatch.project("Nursing Intern").contains("fictional appointment"));
        assertTrue(JobMatch.project("Java Backend Intern").contains("booking"));
        assertTrue(JobMatch.project("Finance Intern").contains("budget"));
    }
}
