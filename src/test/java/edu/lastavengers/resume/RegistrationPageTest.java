package edu.lastavengers.resume;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(RegistrationController.class)
@Import(WebSecurity.class)
@ActiveProfiles("postgres")
class RegistrationPageTest {
    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    static class SecurityForMvcTests {}

    private static final String EMAIL = "student@example.org";
    @Autowired MockMvc mvc;
    @MockitoBean UserRepository users;

    @Test
    void formDoesNotEnforceALengthMinimum() throws Exception {
        mvc.perform(get("/register"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("name=\"password\"")))
            .andExpect(content().string(not(containsString("minlength"))))
            .andExpect(content().string(not(containsString("15 characters"))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "eight123", "é"})
    void shortPasswordsWorkForRegistrationAndLogin(String password) throws Exception {
        mvc.perform(post("/register").with(csrf()).param("email", EMAIL).param("password", password))
            .andExpect(redirectedUrl("/login"));
        var saved = ArgumentCaptor.forClass(UserAccount.class);
        verify(users).saveAndFlush(saved.capture());
        assertNotEquals(password, saved.getValue().passwordHash());
        when(users.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(saved.getValue()));
        mvc.perform(post("/login").with(csrf()).param("username", EMAIL).param("password", "wrong"))
            .andExpect(unauthenticated());
        mvc.perform(post("/login").with(csrf()).param("username", EMAIL).param("password", password))
            .andExpect(authenticated().withUsername(EMAIL)).andExpect(redirectedUrl("/"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/builder?layout=EDITORIAL", "/score", "/drafts"})
    void successfulLoginAlwaysGoesHome(String destination) throws Exception {
        var session = new MockHttpSession();
        mvc.perform(get(destination).session(session))
            .andExpect(redirectedUrl("/login"));
        mvc.perform(post("/register").with(csrf()).param("email", EMAIL).param("password", "test"))
            .andExpect(redirectedUrl("/login"));
        var saved = ArgumentCaptor.forClass(UserAccount.class);
        verify(users).saveAndFlush(saved.capture());
        when(users.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(saved.getValue()));
        mvc.perform(post("/login").session(session).with(csrf())
                .param("username", EMAIL).param("password", "test"))
            .andExpect(authenticated()).andExpect(redirectedUrl("/"));
    }

    @Test
    void rejectsBlankPasswordsAndChecksTheEncoderLimitInBytes() throws Exception {
        for (String invalid : new String[]{"", "   ", "a".repeat(73), "é".repeat(37)}) {
            mvc.perform(post("/register").with(csrf()).param("email", EMAIL).param("password", invalid))
                .andExpect(view().name("register")).andExpect(model().attributeExists("error"));
        }
        verify(users, never()).saveAndFlush(any());
        mvc.perform(post("/register").with(csrf()).param("email", EMAIL).param("password", "é".repeat(36)))
            .andExpect(redirectedUrl("/login"));
    }
}
