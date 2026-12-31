package edu.lastavengers.resume;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;

import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.UnderlinePatterns;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STPageBorderOffset;

import edu.lastavengers.resume.ResumeController.Layout;
import edu.lastavengers.resume.ResumeDocument.Kind;

final class WordExport {
    static byte[] render(ResumeDocument resume) throws IOException {
        var output = new ByteArrayOutputStream();
        try (var word = new XWPFDocument()) {
            pageSetup(word, resume);
            for (var line : resume.lines()) {
                var p = word.createParagraph();
                Kind kind = line.kind();
                p.setSpacingBefore(line.spaceBefore() * 20);
                p.setSpacingAfter(0);
                p.setSpacingBetween(1.08);
                if (kind == Kind.SECTION || kind == Kind.NAME) p.setKeepNext(true);
                if (resume.centered(kind)) p.setAlignment(ParagraphAlignment.CENTER);
                if (kind == Kind.SECTION && resume.layout() == Layout.MODERN) {
                    p.getCTP().getPPr().addNewShd().setFill("EDF2F9");
                }
                for (var part : line.parts()) {
                    if (!p.getRuns().isEmpty()) p.createRun().setText("   ·   ");
                    var run = part.link() == null ? p.createRun() : p.createHyperlinkRun(part.link());
                    if (part.link() != null) run.setUnderline(UnderlinePatterns.SINGLE);
                    run.setFontFamily(resume.serif(kind) ? "Times New Roman" : "Arial");
                    run.setFontSize(resume.size(kind));
                    run.setColor(resume.color(kind));
                    run.setBold(resume.bold(kind));
                    run.setItalic(resume.italic(kind));
                    String[] rows = resume.text(kind, part).split("\n", -1);
                    for (int i = 0; i < rows.length; i++) {
                        if (i > 0) run.addBreak();
                        run.setText(rows[i]);
                    }
                }
            }
            word.write(output);
        }
        return output.toByteArray();
    }

    private static void pageSetup(XWPFDocument word, ResumeDocument resume) {
        // Word measures A4 dimensions and margins in twentieths of a point.
        var page = word.getDocument().getBody().addNewSectPr();
        var size = page.addNewPgSz();
        size.setW(BigInteger.valueOf(11906));
        size.setH(BigInteger.valueOf(16838));
        var margin = page.addNewPgMar();
        margin.setLeft(BigInteger.valueOf(1040));
        margin.setRight(BigInteger.valueOf(1040));
        margin.setTop(BigInteger.valueOf(880));
        margin.setBottom(BigInteger.valueOf(880));
        if (resume.layout() == Layout.CLASSIC || resume.layout() == Layout.MODERN) {
            var borders = page.addNewPgBorders();
            borders.setOffsetFrom(STPageBorderOffset.TEXT);
            var edge = resume.layout() == Layout.MODERN ? borders.addNewLeft() : borders.addNewTop();
            edge.setVal(STBorder.SINGLE);
            edge.setSz(BigInteger.valueOf(24));
            edge.setSpace(BigInteger.valueOf(10));
            edge.setColor(resume.accent());
        }
    }
}
