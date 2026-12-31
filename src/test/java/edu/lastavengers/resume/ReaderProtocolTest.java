package edu.lastavengers.resume;

import java.io.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReaderProtocolTest {
    private DocumentReader.Result roundTrip(DocumentReader.Result result) throws IOException {
        var bytes = new ByteArrayOutputStream();
        DocumentReader.writeResult(new DataOutputStream(bytes), result);
        return DocumentReader.readResult(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
    }

    @Test
    void preservesUnicodeAndFeedback() throws IOException {
        var sample = new DocumentReader.Result("Résumé • 学生", 1,
            List.of(new ResumeChecklist.Check("Images", false, "Remove images.")));
        assertEquals(sample, roundTrip(sample));
    }

    @Test
    void rejectsInvalidResponses() {
        assertThrows(IOException.class, () -> roundTrip(new DocumentReader.Result("x", 3, List.of())));
        assertThrows(IOException.class, () -> roundTrip(new DocumentReader.Result("x".repeat(20001), 1, List.of())));
        var checks = java.util.Collections.nCopies(17, new ResumeChecklist.Check("Test", true, "OK"));
        assertThrows(IOException.class, () -> roundTrip(new DocumentReader.Result("x", 0, checks)));
        assertThrows(IllegalArgumentException.class, () -> roundTrip(new DocumentReader.Result("", -1, List.of())));
    }
}
