package edu.lastavengers.resume;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres")
@Transactional
class AccountFlowIT {
    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository users;

    private final String email = UUID.randomUUID() + "@example.org";
    private final String password = UUID.randomUUID().toString();

    @ParameterizedTest
    @ValueSource(strings = {"1", "longer test password"})
    void registrationAndLoginKeepTheChosenTemplate(String password) throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/register").session(session).with(csrf())
                .param("email", email).param("password", password).param("layout", "MODERN"))
            .andExpect(redirectedUrl("/builder?layout=MODERN"));
        assertNotEquals(password, users.findByEmailIgnoreCase(email).orElseThrow().passwordHash());

        mvc.perform(get("/builder?layout=MODERN").session(session))
            .andExpect(redirectedUrl("/login"));
        mvc.perform(get("/login").session(session)).andExpect(model().attribute("registered", true));
        mvc.perform(post("/login").session(session).with(csrf())
                .param("username", email).param("password", "wrong"))
            .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
        mvc.perform(post("/login").session(session).with(csrf())
                .param("username", email.toUpperCase()).param("password", password))
            .andExpect(authenticated().withUsername(email))
            .andExpect(redirectedUrl("/"));
        mvc.perform(get("/").session(session))
            .andExpect(view().name("gallery"))
            .andExpect(model().attribute("signedIn", true))
            .andExpect(content().string(containsString("class=\"sheet MODERN\"")));
        mvc.perform(post("/logout").session(session).with(csrf()))
            .andExpect(unauthenticated()).andExpect(redirectedUrl("/"));
        assertTrue(session.isInvalid());
    }

    @Test
    void invalidAndDuplicateSubmissionsCannotReplaceAnAccount() throws Exception {
        mvc.perform(post("/register").param("email", email).param("password", password))
            .andExpect(status().isForbidden());
        mvc.perform(post("/register").with(csrf()).param("email", "invalid").param("password", password))
            .andExpect(model().attributeHasFieldErrors("registration", "email"));
        mvc.perform(post("/register").with(csrf()).param("email", email).param("password", "   "))
            .andExpect(view().name("register")).andExpect(model().attributeExists("error"));
        assertTrue(users.findByEmailIgnoreCase(email).isEmpty());

        mvc.perform(post("/register").with(csrf()).param("email", email).param("password", password))
            .andExpect(redirectedUrl("/login"));
        String hash = users.findByEmailIgnoreCase(email).orElseThrow().passwordHash();
        mvc.perform(post("/register").with(csrf()).param("email", email.toUpperCase())
                .param("password", UUID.randomUUID().toString()))
            .andExpect(view().name("register")).andExpect(model().attributeExists("error"));
        assertEquals(hash, users.findByEmailIgnoreCase(email).orElseThrow().passwordHash());
    }
}
