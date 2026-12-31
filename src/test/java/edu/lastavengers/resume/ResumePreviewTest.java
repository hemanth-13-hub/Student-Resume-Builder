package edu.lastavengers.resume;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ResumePreviewTest {
    @Autowired
    MockMvc mvc;

    @Test
    void livePreviewRequiresLogin() throws Exception {
        mvc.perform(post("/preview/live").with(csrf())).andExpect(status().is3xxRedirection());
    }

    @Test
    void livePreviewAcceptsPartialDetailsAndEscapesText() throws Exception {
        mvc.perform(post("/preview/live").with(user("student"))).andExpect(status().isForbidden());
        mvc.perform(post("/preview/live").with(user("student")).with(csrf())
                .param("name", "<b>Sam</b>").param("projects[0].title", "  ")
                .param("portfolio", "javascript:alert(1)"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("&lt;b&gt;Sam&lt;/b&gt;")))
            .andExpect(content().string(not(containsString("javascript:"))))
            .andExpect(content().string(not(containsString("<h3>Projects"))))
            .andExpect(content().string(not(containsString("<form"))));
    }

    @Test
    void previewKeepsMultipleProjectsAndEditValues() throws Exception {
        mvc.perform(post("/preview").with(user("student")).with(csrf()).param("layout", "MODERN")
                .param("name", "Sam").param("college", "Aditya University")
                .param("program", "MBA").param("role", "Finance Intern")
                .param("projects[0].title", "Budget review")
                .param("projects[1].title", "Market survey")
                .param("projects[1].link", "https://example.org/survey")
                .param("jobs[0].title", "Analyst").param("certificates[0].title", "Excel")
                .param("education[0].title", "Central School").param("cgpa", "8.2"))
            .andExpect(view().name("preview"))
            .andExpect(content().string(containsString("class=\"sheet MODERN\"")))
            .andExpect(content().string(containsString("<strong>Budget review</strong>")))
            .andExpect(content().string(containsString("<strong>Market survey</strong>")))
            .andExpect(content().string(containsString("href=\"https://example.org/survey\"")))
            .andExpect(content().string(containsString("CGPA 8.2")))
            .andExpect(content().string(containsString("<strong>Central School</strong>")))
            .andExpect(content().string(containsString("<strong>Analyst</strong>")))
            .andExpect(content().string(containsString("<strong>Excel</strong>")))
            .andExpect(content().string(containsString("name=\"projects[1].title\" value=\"Market survey\"")));
    }

    @Test
    void invalidLinkReturnsFilledForm() throws Exception {
        mvc.perform(post("/preview").with(user("student")).with(csrf()).param("name", "Sam")
                .param("college", "Aditya University").param("program", "B.Tech")
                .param("role", "Intern").param("projects[0].title", "Survey")
                .param("projects[0].link", "file:///example"))
            .andExpect(view().name("builder")).andExpect(model().attributeExists("error"))
            .andExpect(content().string(containsString("value=\"Survey\"")))
            .andExpect(content().string(not(containsString("href=\"file:"))));
    }
}
