package edu.lastavengers.resume;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.xwpf.usermodel.LineSpacingRule;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import static org.junit.jupiter.api.Assertions.*;

class WordFormattingTest {
    @Test
    void leavesUnspecifiedPropertiesAndFixedPointSpacingUnscored() throws Exception {
        try (var doc = new XWPFDocument()) {
            doc.createParagraph().createRun().setText("Education");
            var p = doc.createParagraph();
            p.setSpacingBetween(14, LineSpacingRule.EXACT);
            p.createRun().setText("Example University");
            var checks = new ArrayList<ResumeChecklist.Check>();
            assertEquals("Education\nExample University", WordFormatting.extract(doc, checks));
            assertTrue(checks.isEmpty(), checks::toString);
        }
    }

    @Test
    void acceptsBoundariesAndFlagsOneBadRunOnlyOncePerRule() throws Exception {
        try (var doc = new XWPFDocument()) {
            var title = doc.createParagraph();
            title.setStyle("Title");
            var name = title.createRun();
            name.setText("Example Student");
            name.setFontSize(18);
            var heading = doc.createParagraph();
            heading.setSpacingBetween(1.0);
            var label = heading.createRun();
            label.setText("TECHNICAL SKILLS");
            label.setFontSize(16);
            var body = doc.createParagraph();
            body.setSpacingBetween(1.15);
            var first = body.createRun();
            first.setText("Java");
            first.setFontSize(10);
            first.setFontFamily("Calibri");
            var last = body.createRun();
            last.setText(" SQL");
            last.setFontSize(12);
            var checks = new ArrayList<ResumeChecklist.Check>();
            WordFormatting.extract(doc, checks);
            assertEquals(5, checks.size());
            assertTrue(checks.stream().allMatch(ResumeChecklist.Check::passed), checks::toString);
            name.setFontSize(25);
            label.setFontSize(13.5);
            last.setFontSize(9);
            last.setFontFamily("Comic Sans MS");
            body.setSpacingBetween(1.5);
            checks.clear();
            WordFormatting.extract(doc, checks);
            assertEquals(5, checks.size());
            assertTrue(checks.stream().noneMatch(ResumeChecklist.Check::passed), checks::toString);
        }
    }

    @Test
    void uploadedWordFileExcludesHiddenKeywordsFromScoreAndReview() throws Exception {
        try (var doc = new XWPFDocument()) {
            doc.createParagraph().createRun().setText("Skills");
            var p = doc.createParagraph();
            p.createRun().setText("Java");
            var hidden = p.createRun();
            hidden.setText(" Python");
            hidden.setVanish(true);
            var white = p.createRun();
            white.setText(" AWS");
            white.setColor("FFFFFF");
            p.createRun().setText(" SQL");
            var bytes = new ByteArrayOutputStream();
            doc.write(bytes);
            var result = DocumentReader.read(new MockMultipartFile("file", "Student.docx",
                "application/octet-stream", bytes.toByteArray()));
            assertEquals("Skills\nJava SQL", result.text());
            assertTrue(result.checks().stream().anyMatch(check ->
                check.label().equals("Hidden or white text") && !check.passed()));
        }
    }
}
