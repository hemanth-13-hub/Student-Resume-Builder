package edu.lastavengers.resume;

import java.util.UUID;
import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"NEON_HOST=ep-sample.ap-southeast-1.aws.neon.tech", "NEON_DATABASE=neondb",
        "RENDER_EXTERNAL_HOSTNAME=sample.onrender.com", "MAIL_FROM=test@example.org", "BREVO_API_KEY=example"})
@TestPropertySource(locations = "classpath:application-render.properties")
@ActiveProfiles({"postgres", "production", "render"})
@AutoConfigureMockMvc
@Transactional
class RenderFlowIT {
    // Validate the real hosted settings but connect exclusively to the local test database.
    @TestConfiguration(proxyBeanMethods = false)
    static class LocalDatabase {
        @Bean
        DataSource testDatabase(Environment env) {
            String url = System.getenv().getOrDefault("SPRING_DATASOURCE_URL",
                    "jdbc:postgresql://127.0.0.1:55432/student_resume_builder");
            if (!url.startsWith("jdbc:postgresql://127.0.0.1:") && !url.startsWith("jdbc:postgresql://localhost:")) {
                throw new IllegalStateException("Run with a local test database.");
            }
            return new DriverManagerDataSource(url, env.getRequiredProperty("spring.datasource.username"),
                    env.getRequiredProperty("spring.datasource.password"));
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired Environment env;
    @MockitoBean BrevoMailSender mail;

    @Test
    void readinessIsPublicWhileDraftsRequireVerifiedLogin() throws Exception {
        assertEquals("https://sample.onrender.com/github/callback", env.getProperty("github.callback-url"));
        mvc.perform(get("/ready")).andExpect(status().isOk()).andExpect(content().string(""))
                .andExpect(header().doesNotExist("Set-Cookie"));
        mvc.perform(get("/drafts").secure(true)).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/register")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Send verification code")))
                .andExpect(content().string(containsString("fictional details")));
        String email = UUID.randomUUID() + "@example.org";
        mvc.perform(post("/register").with(csrf()).param("email", email)).andExpect(redirectedUrl("/account/confirm"));
        var message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(message.capture());
        String code = message.getValue().getText().lines().toList().getLast();
        mvc.perform(post("/account/confirm").with(csrf()).param("code", code).param("password", "1"))
                .andExpect(model().attributeExists("error"));
        String password = "Only a fictional password";
        mvc.perform(post("/account/confirm").with(csrf()).param("code", code).param("password", password))
                .andExpect(redirectedUrl("/login"));
        mvc.perform(post("/login").with(csrf()).param("username", email).param("password", password))
                .andExpect(authenticated()).andExpect(redirectedUrl("/"));
    }

    @Test
    void deliveryFailureRemovesTheUnsentCode() throws Exception {
        String email = UUID.randomUUID() + "@example.org";
        doThrow(new MailSendException("test")).when(mail).send(any(SimpleMailMessage.class));
        mvc.perform(post("/register").with(csrf()).param("email", email)).andExpect(redirectedUrl("/account/confirm"));
        verify(mail).send(any(SimpleMailMessage.class));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM account_codes c JOIN users u ON u.id=c.user_id WHERE u.email=?",
                Integer.class, email));
    }

    @Test
    void browserReadsDocumentsAndOnlyTextIsScored() throws Exception {
        mvc.perform(get("/score").with(user("student"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("/score-file.js")))
                .andExpect(content().string(not(containsString("name=\"file\""))))
                .andExpect(content().string(not(containsString("multipart/form-data"))));
        mvc.perform(multipart("/score").file(new MockMultipartFile("file", "Resume.pdf", "application/pdf", new byte[]{1}))
                        .param("role", "Student").with(user("student")).with(csrf()))
                .andExpect(model().attribute("error", containsString("browser"))).andExpect(model().attributeDoesNotExist("score"));
        mvc.perform(post("/score").with(user("student")).with(csrf())
                        .param("role", "Developer").param("resume", "Maya Rao\nSkills\nJava"))
                .andExpect(status().isOk()).andExpect(model().attributeExists("score"));
    }
}
