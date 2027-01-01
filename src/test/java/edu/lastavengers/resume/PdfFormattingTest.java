package edu.lastavengers.resume;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.openpdf.text.Document;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfWriter;
import static org.junit.jupiter.api.Assertions.*;

class PdfFormattingTest {
    private byte[] sample(int x, int heading, int body, boolean visible) throws Exception {
        var output = new ByteArrayOutputStream();
        try (var doc = new Document()) {
            var writer = PdfWriter.getInstance(doc, output);
            doc.open();
            var canvas = writer.getDirectContent();
            var font = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, false);
            canvas.beginText();
            if (visible) {
                canvas.setFontAndSize(font, heading);
                canvas.setTextMatrix(x, 720);
                canvas.showText("Technical Skills");
                canvas.setFontAndSize(font, body);
                canvas.setTextMatrix(x, 680);
                canvas.showText("Java");
            }
            canvas.setFontAndSize(font, 11);
            canvas.setColorFill(Color.WHITE);
            canvas.setTextMatrix(100, 620);
            canvas.showText("Python");
            canvas.setColorFill(Color.BLACK);
            canvas.setTextRenderingMode(PdfContentByte.TEXT_RENDER_MODE_INVISIBLE);
            canvas.setTextMatrix(100, 590);
            canvas.showText("AWS");
            canvas.endText();
        }
        return output.toByteArray();
    }

    private boolean passed(DocumentReader.Result result, String label) {
        return result.checks().stream().filter(c -> c.label().equals(label)).findFirst()
            .orElseThrow(() -> new AssertionError(result.checks())).passed();
    }

    @Test
    void readsVisibleLinesAndChecksEffectiveSizes() throws Exception {
        var result = PdfFormatting.read(sample(52, 14, 12, true));
        assertTrue(result.text().contains("Java"));
        assertFalse(result.text().contains("Python"));
        assertFalse(result.text().contains("AWS"));
        assertFalse(passed(result, "Hidden or white text"));
        assertTrue(passed(result, "PDF edge clearance"));
        assertTrue(passed(result, "PDF font names"));
        assertTrue(passed(result, "Section heading size"));
        assertTrue(passed(result, "Section body size"));
    }

    @Test
    void reportsSmallTextAndNarrowEdges() throws Exception {
        var result = PdfFormatting.read(sample(15, 11, 8, true));
        assertFalse(passed(result, "PDF edge clearance"));
        assertFalse(passed(result, "Section heading size"));
        assertFalse(passed(result, "Section body size"));
    }

    @Test
    void invisibleTextAloneDoesNotQualifyAsAReadablePage() {
        assertThrows(IOException.class, () -> PdfFormatting.read(sample(50, 14, 11, false)));
    }
}
