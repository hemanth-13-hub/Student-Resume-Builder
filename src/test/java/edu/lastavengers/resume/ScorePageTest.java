package edu.lastavengers.resume;

import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.mock;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class ScorePageTest {
    // Exercise the real form, security filter and template without a PostgreSQL account.
    @TestConfiguration(proxyBeanMethods = false)
    static class TestScoring {
        @Bean
        ScoreController scoreController() {
            return new ScoreController(mock(JdbcTemplate.class), mock(UserRepository.class));
        }
    }

    @Autowired MockMvc mvc;

    @Test
    void displaysRoleSpecificFeedbackAndKeepsTextPrivate() throws Exception {
        String text = "Sam Rao\nJava Backend Intern\nprivate@example.org | 9876543210\nSummary\nStudent\n"
            + "Skills\nJavaScript\nProjects\n• Surveyed 20 students\nEducation\nBachelor of Arts, Aditya University, June 2024";
        mvc.perform(post("/score").with(user("student")).with(csrf())
                .param("role", "Java Backend Intern").param("resume", text))
            .andExpect(status().isOk()).andExpect(model().attribute("passed", 16L)).andExpect(model().attribute("score", 94L))
            .andExpect(content().string(containsString("Spring Boot")))
            .andExpect(content().string(not(containsString("private@example.org"))))
            .andExpect(content().string(containsString("No, keep private")))
            .andExpect(model().attributeExists("ticket"));
        mvc.perform(post("/score").with(user("student")).with(csrf())
                .param("role", "Market Research Intern").param("resume", text.replace("Java Backend", "Market Research")))
            .andExpect(model().attribute("score", 100L))
            .andExpect(content().string(not(containsString("Spring Boot"))));
    }

    @Test
    void reviewOnlySuggestsChangesAndEscapesStudentText() throws Exception {
        String original = "Sam Rao\nTech Stack Arsenal\nJava\n- I built a survey for 25 students\nResults was published\n<script>alert(1)</script>";
        mvc.perform(post("/score").with(user("student")).with(csrf())
                .param("role", "Developer").param("resume", original).param("review", "true"))
            .andExpect(model().attribute("reviewText", original))
            .andExpect(content().string(containsString("<ins>Technical Skills</ins>")))
            .andExpect(content().string(containsString("<ins>Results were published</ins>")))
            .andExpect(content().string(containsString("<ins>• Built a survey for 25 students</ins>")))
            .andExpect(content().string(not(containsString("<script>alert(1)</script>"))))
            .andExpect(content().string(containsString("name=\"confirmed\"")))
            .andExpect(content().string(containsString("No, keep private")));
    }

    @Test
    void reviewDownloadRequiresAuthenticationCsrfAndApproval() throws Exception {
        String path = "/score/review/pdf";
        mvc.perform(post(path).with(csrf())).andExpect(status().is3xxRedirection());
        mvc.perform(post(path).with(user("student"))).andExpect(status().isForbidden());
        mvc.perform(post(path).with(user("student")).with(csrf()).param("revised", "Sam"))
            .andExpect(status().isBadRequest());
        for (String bad : new String[]{" ", "a".repeat(20001), "row\n".repeat(501)}) {
            mvc.perform(post(path).with(user("student")).with(csrf()).param("revised", bad).param("confirmed", "true"))
                .andExpect(status().isBadRequest());
        }
    }

    @Test
    void approvedTextCanBeDownloadedWithoutScoringOrSharing() throws Exception {
        for (String format : new String[]{"pdf", "docx"}) {
            var result = mvc.perform(post("/score/review/" + format).with(user("student")).with(csrf())
                    .param("revised", "Sam Rao\nProjects\n• Built a survey for 25 students")
                    .param("confirmed", "true"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(header().string("Content-Disposition", containsString("Reviewed_Resume." + format)))
                .andReturn();
            byte[] bytes = result.getResponse().getContentAsByteArray();
            if (format.equals("pdf")) {
                assertTrue(PdfFormatting.read(bytes).checks().stream()
                    .anyMatch(c -> c.label().equals("PDF font names") && c.passed()));
                try (var reader = new PdfReader(bytes)) {
                    assertTrue(new PdfTextExtractor(reader).getTextFromPage(1).contains("Built a survey for 25 students"));
                }
            } else {
                try (var word = new XWPFDocument(new ByteArrayInputStream(bytes))) {
                    assertEquals("• Built a survey for 25 students", word.getParagraphs().getLast().getText());
                }
            }
        }
    }

    @Test
    void uploadedExportsAreScoredWithoutEchoingTheDocument() throws Exception {
        for (String format : new String[]{"pdf", "docx"}) {
            byte[] bytes = mvc.perform(post("/download/" + format).with(user("student")).with(csrf())
                    .param("name", "Private Student").param("role", "Finance Intern")
                    .param("college", "Example University").param("program", "MBA")
                    .param("experience", "Developed a budget"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
            var file = new MockMultipartFile("file", "First_Last_Resume." + format, "application/octet-stream", bytes);
            // A configured but offline reader must never cause local parsing of a valid upload.
            var error = assertThrows(IllegalArgumentException.class,
                () -> DocumentReader.read(file, "missing-reader-" + java.util.UUID.randomUUID()));
            assertTrue(error.getMessage().contains("reader is unavailable"));
            var response = mvc.perform(multipart("/score").file(file).with(user("student")).with(csrf()).param("role", "Finance Intern"))
                .andExpect(model().attributeExists("score", "ticket"))
                .andExpect(content().string(not(containsString("Private Student"))))
                .andExpect(content().string(containsString("No, keep private")));
            if (format.equals("pdf")) {
                response.andExpect(content().string(containsString("PDF edge clearance")))
                    .andExpect(content().string(containsString("Section body size")));
            }
            if (format.equals("docx")) {
                for (String label : new String[]{"Explicit fonts", "Section heading size", "Section body size", "Line spacing"}) {
                    response.andExpect(content().string(containsString(label)));
                }
            }
        }
    }

    @Test
    void invalidFilesCannotIssueSharingTickets() throws Exception {
        for (var file : new MockMultipartFile[]{
                new MockMultipartFile("file", "image.png", "image/png", new byte[]{1}),
                new MockMultipartFile("file", "Bad#.pdf", "application/pdf", new byte[]{1}),
                new MockMultipartFile("file", "fake.pdf", "application/pdf", new byte[]{1}),
                new MockMultipartFile("file", "big.docx", "application/octet-stream", new byte[2_000_000])}) {
            mvc.perform(multipart("/score").file(file).with(user("student")).with(csrf()).param("role", "Nursing Intern"))
                .andExpect(model().attributeExists("error")).andExpect(model().attributeDoesNotExist("ticket", "score"));
        }
    }

    @Test
    void scoringStillRequiresLoginCsrfAndValidText() throws Exception {
        mvc.perform(post("/score").with(csrf())).andExpect(status().is3xxRedirection());
        mvc.perform(post("/score").with(user("student"))).andExpect(status().isForbidden());
        mvc.perform(post("/score").with(user("student")).with(csrf())
                .param("role", "Finance Intern").param("resume", "x".repeat(20001)))
            .andExpect(model().attributeExists("error"))
            .andExpect(model().attributeDoesNotExist("ticket", "score"));
    }
}
