package edu.lastavengers.resume;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres")
@Transactional
class StudentDashboardIT {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired DraftRepository drafts;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired SessionRegistry sessions;
    private final String password = UUID.randomUUID().toString();

    private UserAccount student() {
        return users.saveAndFlush(new UserAccount(UUID.randomUUID() + "@example.org", password, encoder));
    }

    private MockHttpSession login(UserAccount account, String secret) throws Exception {
        var session = new MockHttpSession();
        mvc.perform(post("/login").session(session).with(csrf()).param("username", account.getEmail())
            .param("password", secret)).andExpect(redirectedUrl("/"));
        return session;
    }

    @Test
    void aCopyBelongsOnlyToItsOwnerAndCanBeEditedSeparately() throws Exception {
        var owner = student();
        var other = student();
        var asOwner = user(owner.getEmail());
        mvc.perform(get("/drafts")).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/drafts").with(asOwner).with(csrf()).param("layout","ENGINEERING")
                .param("draftTitle","My <draft>").param("name","Example Student"))
                .andExpect(status().is3xxRedirection());
        var id = drafts.list(owner.getId()).getFirst().id();
        String copy = "/drafts/" + id + "/copy";
        mvc.perform(post(copy).with(asOwner)).andExpect(status().isForbidden());
        mvc.perform(post(copy).with(user(other.getEmail())).with(csrf())).andExpect(status().isNotFound());
        assertTrue(drafts.list(other.getId()).isEmpty());
        mvc.perform(post(copy).with(asOwner).with(csrf())).andExpect(flash().attribute("copied", true));
        var saved = drafts.list(owner.getId());
        assertEquals(2, saved.size());
        long clone = saved.getFirst().id();
        assertNotEquals(id, clone);
        assertEquals("Copy of My <draft>", saved.getFirst().title());
        assertEquals(drafts.find(owner.getId(), id).orElseThrow().content(),
                drafts.find(owner.getId(), clone).orElseThrow().content());
        mvc.perform(post("/drafts").with(asOwner).with(csrf()).param("draftId", Long.toString(clone))
                .param("layout","RESEARCH").param("name","Updated")).andExpect(redirectedUrl("/drafts/" + clone));
        assertEquals("Example Student", drafts.find(owner.getId(),id).orElseThrow().content().name());
        mvc.perform(get("/drafts").with(asOwner)).andExpect(content().string(containsString("My &lt;draft&gt;")))
                .andExpect(content().string(not(containsString(other.getEmail()))));
    }

    @Test
    void otherSessionsExpireWithoutSigningOutAnotherStudent() throws Exception {
        var student = student();
        var current = login(student,password);
        var second = login(student,password);
        var other = login(student(),password);
        mvc.perform(post("/drafts/sign-out-others").session(current)).andExpect(status().isForbidden());
        mvc.perform(post("/drafts/sign-out-others").session(current).with(csrf()))
                .andExpect(redirectedUrl("/drafts#settings"));
        assertTrue(sessions.getSessionInformation(second.getId()).isExpired());
        assertFalse(sessions.getSessionInformation(other.getId()).isExpired());
        mvc.perform(get("/drafts").session(current)).andExpect(status().isOk());
    }

    @Test
    void passwordChangeChecksCurrentPasswordAndRevokesOldCodesAndSessions() throws Exception {
        var owner = student();
        var first = login(owner,password);
        var second = login(owner,password);
        String next = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO account_codes(user_id,digest) VALUES (?,?)", owner.getId(), new byte[32]);
        mvc.perform(post("/drafts/password").session(first)).andExpect(status().isForbidden());
        mvc.perform(post("/drafts/password").session(first).with(csrf()).param("currentPassword","wrong")
                .param("newPassword",next).param("repeatPassword",next)).andExpect(flash().attributeExists("settingsError"));
        mvc.perform(post("/drafts/password").session(first).with(csrf()).param("currentPassword",password)
                .param("newPassword",next).param("repeatPassword","wrong")).andExpect(flash().attributeExists("settingsError"));
        mvc.perform(post("/drafts/password").session(first).with(csrf()).param("currentPassword",password)
                .param("newPassword",next).param("repeatPassword",next)).andExpect(redirectedUrl("/login"));
        assertTrue(first.isInvalid());
        assertTrue(sessions.getSessionInformation(second.getId()).isExpired());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM account_codes WHERE user_id=?",Integer.class,owner.getId()));
        assertFalse(jdbc.queryForObject("SELECT email_verified FROM users WHERE id=?",Boolean.class,owner.getId()));
        String hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE id=?",String.class,owner.getId());
        assertTrue(encoder.matches(next,hash));
        assertFalse(encoder.matches(password,hash));
    }
}
