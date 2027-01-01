package edu.lastavengers.resume;

import java.io.ByteArrayInputStream;
import java.util.stream.Collectors;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ResumeDownloadTest {
    @Autowired MockMvc mvc;

    private MockHttpServletRequestBuilder sample(String path, String layout) {
        return post(path).with(user("student")).with(csrf())
            .param("layout", layout).param("name", "José Rao").param("role", "Research Intern")
            .param("program", "MBA").param("college", "Aditya University")
            .param("draftTitle", "Private draft").param("portfolio", "https://example.org/portfolio")
            .param("projects[0].title", "Sales & pricing").param("projects[1].title", "Book exchange")
            .param("projects[1].link", "https://example.org/books")
            .param("achievements", "First award\r\nSecond award");
    }

    @ParameterizedTest
    @ValueSource(strings = {"CLASSIC", "MODERN", "EDITORIAL", "ENGINEERING", "CLINICAL", "BUSINESS", "RESEARCH", "PORTFOLIO"})
    void bothFormatsContainTheCurrentPreviewWithoutScoring(String layout) throws Exception {
        mvc.perform(sample("/preview", layout))
            .andExpect(content().string(containsString("formaction=\"/download/pdf\"")))
            .andExpect(content().string(containsString("formaction=\"/download/template-pdf\"")))
            .andExpect(content().string(containsString("formaction=\"/download/docx\"")));
        var pdf = mvc.perform(sample("/download/pdf", layout))
            .andExpect(status().isOk()).andExpect(content().contentType("application/pdf"))
            .andExpect(header().string("Content-Disposition", containsString("resume.pdf")))
            .andExpect(header().string("Cache-Control", containsString("no-store")))
            .andReturn().getResponse().getContentAsByteArray();
        var parsed = PdfFormatting.read(pdf);
        assertTrue(parsed.text().contains("https://example.org/portfolio"));
        for (var label : new String[]{"PDF font names", "Section heading size", "Section body size", "PDF edge clearance"}) {
            assertTrue(parsed.checks().stream().anyMatch(c -> c.label().equals(label) && c.passed()),
                () -> layout + " " + label + " " + parsed.checks());
        }
        try (var reader = new PdfReader(pdf)) {
            assertEquals(1, reader.getNumberOfPages());
            String text = new PdfTextExtractor(reader).getTextFromPage(1);
            checkContent(text, layout);
        }
        var styled = mvc.perform(sample("/download/template-pdf", layout))
            .andExpect(status().isOk()).andExpect(content().contentType("application/pdf"))
            .andReturn().getResponse().getContentAsByteArray();
        try (var reader = new PdfReader(styled)) {
            checkContent(new PdfTextExtractor(reader).getTextFromPage(1), layout);
        }
        var docx = mvc.perform(sample("/download/docx", layout))
            .andExpect(status().isOk())
            .andExpect(content().contentType("application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
            .andExpect(header().string("Content-Disposition", containsString("resume.docx")))
            .andReturn().getResponse().getContentAsByteArray();
        try (var word = new XWPFDocument(new ByteArrayInputStream(docx))) {
            String text = word.getParagraphs().stream().map(p -> p.getText()).collect(Collectors.joining("\n"));
            checkContent(text, layout);
            assertEquals(2, word.getHyperlinks().length);
            assertEquals(layout.equals("EDITORIAL") || layout.equals("BUSINESS"),
                word.getParagraphs().getFirst().getAlignment().name().equals("CENTER"));
        }
    }

    @ParameterizedTest
    @CsvSource({
        "ENGINEERING,Skills Projects Experience Education Certifications Achievements",
        "CLINICAL,Education Certifications Experience Skills Projects Achievements",
        "BUSINESS,Experience Achievements Projects Skills Education Certifications",
        "RESEARCH,Education Projects Achievements Experience Skills Certifications",
        "PORTFOLIO,Projects Skills Achievements Experience Education Certifications"
    })
    void sectionOrderMatchesAcrossPreviewsAndFiles(String layout, String headings) throws Exception {
        mvc.perform(get("/").param("layout", layout))
            .andExpect(status().isOk()).andExpect(model().attribute("layout", ResumeController.Layout.valueOf(layout)))
            .andExpect(content().string(containsString("data-layout=\"" + layout + "\"")));
        for (String path : new String[]{"/preview/live", "/preview", "/download/pdf", "/download/docx"}) {
            var result = mvc.perform(sample(path, layout).param("technicalSkills", "Java")
                    .param("summary", "Organized events for 80 students").param("github", "https://github.com/sam")
                    .param("jobs[0].title", "Assistant").param("certificates[0].title", "Training"))
                .andExpect(status().isOk()).andReturn().getResponse();
            String output;
            if (path.endsWith("pdf")) {
                try (var pdf = new PdfReader(result.getContentAsByteArray())) {
                    output = new PdfTextExtractor(pdf).getTextFromPage(1);
                }
            } else if (path.endsWith("docx")) {
                try (var word = new XWPFDocument(new ByteArrayInputStream(result.getContentAsByteArray()))) {
                    output = word.getParagraphs().stream().map(p -> p.getText()).collect(Collectors.joining("\n"));
                    assertFalse(word.getDocument().getBody().getSectPr().isSetPgBorders());
                }
            } else {
                output = result.getContentAsString();
            }
            int previous = output.indexOf("Organized events for 80 students");
            assertTrue(previous >= 0, path);
            assertTrue(output.contains("https://github.com/sam"), path);
            for (String label : headings.split(" ")) {
                String heading = path.startsWith("/preview") ? "<h3>" + label + "</h3>"
                    : layout.equals("CLINICAL") ? label : label.toUpperCase(java.util.Locale.ROOT);
                int position = output.indexOf(heading);
                assertTrue(position > previous, path + " misplaced " + heading);
                previous = position;
            }
            assertTrue(output.contains("https://example.org/portfolio"));
        }
    }

    private void checkContent(String text, String layout) {
        for (String value : new String[]{"José Rao", "Aditya University", "Sales & pricing", "Book exchange",
                "https://example.org/books", "First award", "Second award",
                layout.equals("EDITORIAL") || layout.equals("CLINICAL") ? "Education" : "EDUCATION"}) {
            assertTrue(text.contains(value), () -> "Missing " + value + " in " + text);
        }
        assertFalse(text.contains("Private draft"));
        assertFalse(text.toLowerCase().contains("certifications"));
    }

    @Test
    void longPdfContinuesToTheLastSection() throws Exception {
        byte[] pdf = mvc.perform(sample("/download/pdf", "MODERN")
                .param("experience", "Helped at the student library.\n".repeat(120)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (var reader = new PdfReader(pdf)) {
            assertTrue(reader.getNumberOfPages() > 1);
            assertTrue(new PdfTextExtractor(reader).getTextFromPage(reader.getNumberOfPages()).contains("Second award"));
        }
    }

    @Test
    void missingGlyphsReturnAnEditablePreview() throws Exception {
        mvc.perform(sample("/download/pdf", "CLASSIC").param("location", "తెలుగు"))
            .andExpect(view().name("preview")).andExpect(model().attributeExists("exportError"))
            .andExpect(content().string(containsString("తెలుగు")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"pdf", "template-pdf", "docx"})
    void directRequestsRequireLoginCsrfAndValidInputs(String format) throws Exception {
        String path = "/download/" + format;
        mvc.perform(post(path).with(csrf())).andExpect(status().is3xxRedirection());
        mvc.perform(post(path).with(user("student"))).andExpect(status().isForbidden());
        mvc.perform(post(path).with(user("student")).with(csrf())).andExpect(status().isBadRequest());
        mvc.perform(sample(path, "CLASSIC").param("github", "https://github.com.example.org/sam"))
            .andExpect(status().isBadRequest()).andExpect(view().name("builder"));
        mvc.perform(sample(path, "CLASSIC").param("linkedin", "javascript:alert(1)"))
            .andExpect(status().isBadRequest()).andExpect(view().name("builder"));
    }
}
