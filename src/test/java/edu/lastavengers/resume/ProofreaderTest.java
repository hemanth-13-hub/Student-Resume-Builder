package edu.lastavengers.resume;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProofreaderTest {
    @Test
    void suggestionsPreserveOriginalAndCombineRelatedChanges() {
        String text = "EXPERIANCE\n- I developped a application for the the department";
        var edits = ResumeReview.suggestions(text);
        assertEquals(2, edits.size());
        assertEquals("EXPERIENCE", edits.getFirst().after());
        assertTrue(edits.getLast().proofreading());
        assertEquals(text.lines().toList().getLast(), edits.getLast().before());
        assertEquals("• Developed an application for the department", edits.getLast().after());
    }

    @Test
    void correctsCommonGrammarWithoutChangingAddressesOrPaths() {
        assertEquals("the team", Proofreader.suggest("the ".repeat(4900) + "team"));
        assertEquals("Results were published by a university", Proofreader.suggest("Results was published by an university"));
        String contacts = "teh@example.org https://github.com/teh/experiance my_site/teh resume.dev/teh";
        assertEquals(contacts + " the team", Proofreader.suggest(contacts + " teh team"));
        assertTrue(ResumeReview.suggestions("Built an API for 200 users\nDesigned a user survey").isEmpty());
    }
}
