package edu.lastavengers.resume;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"resume.mail-enabled=true", "resume.mail-from=noreply@example.org"})
@AutoConfigureMockMvc
@ActiveProfiles("postgres")
@Transactional
class AccountCodesIT {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean JavaMailSender mail;

    @Test
    void verificationAndResetRequireFreshSingleUseCodes() throws Exception {
        String email = UUID.randomUUID() + "@example.org";
        mvc.perform(get("/register")).andExpect(status().isOk());
        mvc.perform(get("/account/recover")).andExpect(status().isOk());
        mvc.perform(post("/account/recover").param("email", email)).andExpect(status().isForbidden());
        mvc.perform(post("/account/recover").with(csrf()).param("email", email))
            .andExpect(redirectedUrl("/account/confirm"));
        verifyNoInteractions(mail);
        mvc.perform(post("/register").with(csrf()).param("email", email))
            .andExpect(redirectedUrl("/account/confirm"));
        mvc.perform(get("/account/confirm")).andExpect(status().isOk());
        var messages = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(messages.capture());
        String code = messages.getValue().getText().lines().toList().getLast();
        assertEquals(email, messages.getValue().getTo()[0]);
        mvc.perform(post("/account/confirm").with(csrf()).param("code", code).param("password", "first password here"))
            .andExpect(redirectedUrl("/login"));
        mvc.perform(post("/account/confirm").with(csrf()).param("code", code).param("password", "wrong"))
            .andExpect(model().attributeExists("error"));
        mvc.perform(post("/login").with(csrf()).param("username", email).param("password", "first password here"))
            .andExpect(authenticated());
        for (int i=0; i<2; i++) {
            mvc.perform(post("/account/recover").with(csrf()).param("email", email))
                .andExpect(redirectedUrl("/account/confirm"));
        }
        verify(mail, times(2)).send(messages.capture());
        String reset = messages.getValue().getText().lines().toList().getLast();
        assertNotEquals(code, reset);
        mvc.perform(post("/account/confirm").with(csrf()).param("code", reset).param("password", "replacement password"))
            .andExpect(redirectedUrl("/login"));
        mvc.perform(post("/login").with(csrf()).param("username", email).param("password", "first password here"))
            .andExpect(unauthenticated());
        mvc.perform(post("/login").with(csrf()).param("username", email).param("password", "replacement password"))
            .andExpect(authenticated());
        mvc.perform(post("/account/recover").with(csrf()).param("email", email));
        verify(mail, times(3)).send(messages.capture());
        jdbc.update("UPDATE account_codes SET issued_at = now() - interval '16 minutes' WHERE user_id = (SELECT id FROM users WHERE email = ?)", email);
        mvc.perform(post("/account/confirm").with(csrf()).param("password", "expired")
            .param("code", messages.getValue().getText().lines().toList().getLast()))
            .andExpect(model().attributeExists("error"));
    }
}
