package edu.lastavengers.resume;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.EnumMap;

import org.librepdf.openpdf.fonts.Liberation;
import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfWriter;

import edu.lastavengers.resume.ResumeController.Layout;
import edu.lastavengers.resume.ResumeDocument.Kind;

final class PdfExport {
    static class UnsupportedText extends IOException {}

    static byte[] render(ResumeDocument resume, boolean ats) throws IOException {
        var output = new ByteArrayOutputStream();
        var fonts = new EnumMap<Kind, Font>(Kind.class);
        try (var pdf = new Document(PageSize.A4, 52, 52, 44, 44)) {
            var writer = PdfWriter.getInstance(pdf, output);
            writer.setPageEvent(new PdfPageEventHelper() {
                @Override
                public void onEndPage(PdfWriter writer, Document page) {
                    if (ats || resume.layout().isProfessional()) return;
                    var canvas = writer.getDirectContentUnder();
                    canvas.setColorFill(Color.decode("#" + resume.accent()));
                    if (resume.layout() == Layout.CLASSIC) {
                        canvas.rectangle(page.left(), page.top() + 8, page.right() - page.left(), 3);
                    } else if (resume.layout() == Layout.MODERN) {
                        canvas.rectangle(page.left() - 18, page.bottom(), 4, page.top() - page.bottom());
                    }
                    canvas.fill();
                }
            });
            pdf.open();
            for (var line : resume.lines()) {
                Kind kind = line.kind();
                // Leave room for the first entry under each heading.
                float available = writer.getVerticalPosition(true) - pdf.bottom();
                if ((kind == Kind.SECTION && available < 76) || (kind == Kind.TITLE && available < 40)) {
                    pdf.newPage();
                }
                if (!ats && kind == Kind.SECTION && resume.layout() == Layout.MODERN) {
                    var canvas = writer.getDirectContentUnder();
                    canvas.setColorFill(new Color(0xEDF2F9));
                    canvas.rectangle(pdf.left(), writer.getVerticalPosition(true) - 30, pdf.right() - pdf.left(), 19);
                    canvas.fill();
                }
                if (!fonts.containsKey(kind)) {
                    fonts.put(kind, ats ? atsFont(resume, kind) : templateFont(resume, kind));
                }
                Font font = fonts.get(kind);
                var paragraph = new Paragraph();
                paragraph.setLeading(font.getSize() * (ats || resume.layout().isProfessional() ? 1.12f : 1.25f));
                paragraph.setSpacingBefore(line.spaceBefore());
                if (resume.centered(kind)) paragraph.setAlignment(Element.ALIGN_CENTER);
                if (!ats && kind == Kind.SECTION && resume.layout() == Layout.MODERN) paragraph.setIndentationLeft(5);
                for (var part : line.parts()) {
                    String text = ats && part.link() != null ? part.link() : resume.text(kind, part);
                    if (text.codePoints().anyMatch(c -> c != '\n' && !font.getBaseFont().charExists(c))) {
                        throw new UnsupportedText();
                    }
                    if (!paragraph.isEmpty()) paragraph.add(new Chunk(ats ? " | " : "   ·   ", font));
                    var chunk = new Chunk(text, font);
                    if (part.link() != null) chunk.setAnchor(part.link()).setUnderline(0.5f, -1.5f);
                    paragraph.add(chunk);
                }
                pdf.add(paragraph);
            }
        }
        return output.toByteArray();
    }

    private static Font atsFont(ResumeDocument resume, Kind kind) throws IOException {
        int size = switch (kind) {
            case NAME -> 22;
            case SECTION -> 14;
            case ROLE -> 12;
            case CONTACT, LINK -> 10;
            default -> 11;
        };
        String style = resume.bold(kind) || kind == Kind.NAME ? "Bold"
            : resume.italic(kind) ? "Italic" : "Regular";
        String file = "Roboto-" + style + ".ttf";
        try (var stream = PdfExport.class.getResourceAsStream("/fonts/ttf/Roboto/" + file)) {
            if (stream == null) throw new IOException("Missing bundled font " + file);
            var face = BaseFont.createFont(file, BaseFont.IDENTITY_H, BaseFont.EMBEDDED,
                true, stream.readAllBytes(), null);
            return new Font(face, size, Font.NORMAL, new Color(0x23282D));
        }
    }

    private static Font templateFont(ResumeDocument resume, Kind kind) throws IOException {
        Liberation face;
        if (resume.italic(kind)) face = Liberation.SERIF_ITALIC;
        else if (resume.serif(kind)) face = resume.bold(kind) ? Liberation.SERIF_BOLD : Liberation.SERIF;
        else face = resume.bold(kind) ? Liberation.SANS_BOLD : Liberation.SANS;
        Font font = face.create(resume.size(kind));
        font.setColor(Color.decode("#" + resume.color(kind)));
        return font;
    }
}
