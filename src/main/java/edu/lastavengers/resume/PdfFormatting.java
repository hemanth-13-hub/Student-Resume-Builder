package edu.lastavengers.resume;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.contentstream.operator.color.*;
import org.apache.pdfbox.contentstream.operator.text.SetTextRenderingMode;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.graphics.color.*;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

import edu.lastavengers.resume.ResumeChecklist.Check;

/** Runs only in the bounded reader. Positions are estimates, not native document margins. */
final class PdfFormatting extends PDFTextStripper {
    private static final Pattern STANDARD = Pattern.compile(
        "(?i)(Arial|Calibri|Helvetica|Georgia|TimesNewRoman|Roboto)(?:[-,]?(?:Regular|Bold|Italic|Oblique|PS|MT|Roman))*");
    private final List<Check> checks = new ArrayList<>();
    private final boolean[] readable = new boolean[2];
    private final StringBuilder line = new StringBuilder();
    private float smallest = Float.MAX_VALUE, largest;
    private boolean images, hidden, inSection, headingSeen, bodySeen, fontSeen, measured;
    private boolean fontsOk = true, headingsOk = true, bodyOk = true, clearEdges = true;
    private float unit;

    private PdfFormatting() {
        addOperator(new SetTextRenderingMode(this));
        addOperator(new SetNonStrokingColorSpace(this));
        addOperator(new SetNonStrokingColor(this));
        addOperator(new SetNonStrokingColorN(this));
        addOperator(new SetNonStrokingDeviceGrayColor(this));
        addOperator(new SetNonStrokingDeviceRGBColor(this));
        addOperator(new SetNonStrokingDeviceCMYKColor(this));
    }

    static DocumentReader.Result read(byte[] bytes) throws IOException {
        try (var pdf = Loader.loadPDF(bytes)) {
            if (pdf.isEncrypted()) throw new IOException();
            int pages = pdf.getNumberOfPages();
            if (pages < 1) throw new IOException();
            if (pages > 2) return new DocumentReader.Result("", -1, List.of());
            var reader = new PdfFormatting();
            String text = reader.getText(pdf);
            for (int i = 0; i < pages; i++) if (!reader.readable[i]) throw new IOException();
            reader.finishLine();
            reader.report();
            return new DocumentReader.Result(text, pages, reader.checks);
        }
    }

    @Override public boolean isShouldProcessColorOperators() { return true; }

    @Override protected void startPage(PDPage page) throws IOException {
        super.startPage(page);
        unit = page.getUserUnit();
        var resources = page.getResources();
        if (resources != null) {
            for (var key : resources.getXObjectNames()) if (resources.isImageXObject(key)) images = true;
        }
    }

    private static boolean white(PDColor color) {
        float[] c = color.getComponents();
        if (color.getColorSpace() instanceof PDDeviceGray) return c.length == 1 && c[0] == 1;
        if (color.getColorSpace() instanceof PDDeviceRGB) return c.length == 3 && c[0] == 1 && c[1] == 1 && c[2] == 1;
        if (color.getColorSpace() instanceof PDDeviceCMYK) return c.length == 4 && c[0] == 0 && c[1] == 0 && c[2] == 0 && c[3] == 0;
        return false;
    }

    @Override protected void processTextPosition(TextPosition glyph) {
        var state = getGraphicsState();
        var mode = state.getTextState().getRenderingMode();
        if (!mode.isStroke() && (!mode.isFill() || state.getNonStrokeAlphaConstant() == 0
                || white(state.getNonStrokingColor()))) {
            if (!glyph.getUnicode().isBlank()) hidden = true;
            return;
        }
        if (glyph.getUnicode().codePoints().anyMatch(Character::isLetter)) {
            readable[getCurrentPageNo() - 1] = true;
        }
        super.processTextPosition(glyph);
    }

    @Override protected void writeString(String text, List<TextPosition> positions) throws IOException {
        for (var glyph : positions) {
            if (glyph.getUnicode().isBlank()) continue;
            String family = glyph.getFont().getName();
            if (family != null && !family.isBlank()) {
                fontSeen = true;
                fontsOk &= STANDARD.matcher(family.replaceFirst("^[A-Z]{6}\\+", "").replace(" ", "")).matches();
            }
            if (glyph.getRotation() != 0 || glyph.getDir() != 0) continue;
            float size = glyph.getYScale() * unit;
            if (size > 0 && Float.isFinite(size)) {
                smallest = Math.min(smallest, size);
                largest = Math.max(largest, size);
            }
            measured = true;
            clearEdges &= glyph.getX() * unit >= 36 && (glyph.getY() - glyph.getHeight()) * unit >= 36
                && (glyph.getPageWidth() - glyph.getEndX()) * unit >= 36
                && (glyph.getPageHeight() - glyph.getY()) * unit >= 36;
        }
        if (!line.isEmpty()) line.append(' ');
        line.append(text);
        super.writeString(text, positions);
    }

    @Override protected void writeLineSeparator() throws IOException {
        finishLine();
        super.writeLineSeparator();
    }

    @Override protected void writeParagraphEnd() throws IOException {
        finishLine();
        super.writeParagraphEnd();
    }

    private void finishLine() {
        boolean heading = AtsRubric.isSectionHeading(line.toString().strip());
        if (heading) inSection = true;
        if (largest > 0 && inSection) {
            if (heading) {
                headingSeen = true;
                headingsOk &= smallest >= 13.99 && largest <= 16.01;
            } else {
                bodySeen = true;
                bodyOk &= smallest >= 9.99 && largest <= 12.01;
            }
        }
        smallest = Float.MAX_VALUE;
        largest = 0;
        line.setLength(0);
    }

    private void report() {
        checks.add(new Check("PDF image resources", !images, "Remove images and keep the document text-based."));
        if (hidden) checks.add(new Check("Hidden or white text", false, "Remove invisible or white text. It was excluded from this assessment."));
        if (fontSeen) checks.add(new Check("PDF font names", fontsOk, "Use Arial, Calibri, Helvetica, Georgia, Times New Roman or Roboto. Check for substituted fonts during export."));
        if (measured) checks.add(new Check("PDF edge clearance", clearEdges, "Keep horizontal text at least half an inch from the page edges."));
        if (headingSeen) checks.add(new Check("Section heading size", headingsOk, "Set section headings to 14–16 pt."));
        if (bodySeen) checks.add(new Check("Section body size", bodyOk, "Set text inside sections to 10–12 pt."));
    }
}
