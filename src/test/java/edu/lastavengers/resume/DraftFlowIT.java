package edu.lastavengers.resume;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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
class DraftFlowIT {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired DraftRepository drafts;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Test
    void scoringIsPrivateAndOnlyAnApprovedCopyCanBeRetained() throws Exception {
        var owner = student();
        String email = owner.getEmail();
        var session = new org.springframework.mock.web.MockHttpSession();
        mvc.perform(get("/score")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/score").with(user(email)))
            .andExpect(content().string(not(containsString("No, keep private"))));
        mvc.perform(post("/preview").with(user(email)).with(csrf()).param("name", "Sam")
                .param("college", "University").param("program", "MBA").param("role", "Finance Intern"))
            .andExpect(content().string(containsString("action=\"/score\"")));
        var result = mvc.perform(post("/score").session(session).with(user(email)).with(csrf())
                .param("role", "Finance Intern").param("resume", "private@example.org Education Skills Projects Finance"))
            .andExpect(model().attribute("score", 100L))
            .andExpect(content().string(containsString("No, keep private")))
            .andExpect(content().string(not(containsString("private@example.org")))).andReturn();
        String ticket = (String) result.getModelAndView().getModel().get("ticket");
        String copy = "Example project <budget>";
        mvc.perform(post("/score/permission").session(session).with(user(email)).with(csrf())
                .param("ticket", ticket).param("copy", copy)).andExpect(status().isBadRequest());
        mvc.perform(post("/score/permission").session(session).with(user(email))
                .param("ticket", ticket).param("copy", copy).param("approve", "true")).andExpect(status().isForbidden());
        mvc.perform(get("/permissions").with(user(email)))
            .andExpect(content().string(containsString("no pending gallery copies")));
        mvc.perform(post("/score/permission").session(session).with(user(email)).with(csrf())
                .param("ticket", ticket).param("copy", copy).param("approve", "true"))
            .andExpect(redirectedUrl("/permissions"));
        mvc.perform(post("/score/permission").session(session).with(user(email)).with(csrf())
                .param("ticket", ticket).param("copy", copy).param("approve", "true"))
            .andExpect(status().isConflict());
        mvc.perform(get("/permissions").with(user(email)))
            .andExpect(content().string(containsString("Example project &lt;budget&gt;")));
        mvc.perform(get("/")).andExpect(content().string(not(containsString("Example project"))));
        String other = student().getEmail();
        mvc.perform(get("/permissions").with(user(other)))
            .andExpect(content().string(not(containsString("Example project"))));
        long id = jdbc.queryForObject("SELECT id FROM gallery_permissions WHERE owner_id = ?", Long.class, owner.getId());
        String withdraw = "/permissions/" + id + "/withdraw";
        mvc.perform(post(withdraw).with(user(other)).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post(withdraw).with(user(email)).with(csrf())).andExpect(redirectedUrl("/permissions"));
        mvc.perform(get("/permissions").with(user(email)))
            .andExpect(content().string(containsString("no pending gallery copies")));
    }

    private UserAccount student() {
        return users.saveAndFlush(new UserAccount(UUID.randomUUID() + "@example.org",
            UUID.randomUUID().toString(), encoder));
    }

    @Test
    void incompleteDraftCanBeReopenedUpdatedAndDeleted() throws Exception {
        var owner = student();
        String email = owner.getEmail();
        mvc.perform(get("/builder?draftId=17").with(user(email)))
            .andExpect(content().string(containsString("Save draft")))
            .andExpect(content().string(not(containsString("name=\"draftId\""))));
        mvc.perform(post("/drafts").with(user(email)).with(csrf())
                .param("draftTitle", "Summer placement").param("layout", "EDITORIAL")
                .param("projects[0].title", "Library").param("projects[1].title", "Book exchange")
                .param("projects[1].description", "Organized a book fair."))
            .andExpect(status().is3xxRedirection()).andExpect(flash().attribute("saved", true));
        long id = drafts.list(owner.getId()).getFirst().id();
        String url = "/drafts/" + id;
        mvc.perform(get("/drafts").with(user(email)))
            .andExpect(content().string(containsString("Summer placement")))
            .andExpect(content().string(containsString(url + "/delete")));
        mvc.perform(get(url).with(user(email)))
            .andExpect(content().string(containsString("name=\"layout\" value=\"EDITORIAL\"")))
            .andExpect(content().string(containsString("name=\"draftId\" value=\"" + id + "\"")))
            .andExpect(content().string(containsString("value=\"Book exchange\"")))
            .andExpect(content().string(containsString("Organized a book fair.")));
        mvc.perform(post("/preview").with(user(email)).with(csrf()).param("draftId", "" + id)
                .param("layout", "EDITORIAL").param("draftTitle", "Summer placement"))
            .andExpect(view().name("builder")).andExpect(model().attributeExists("error"))
            .andExpect(content().string(containsString("name=\"draftId\" value=\"" + id + "\"")));
        mvc.perform(post("/drafts").with(user(email)).with(csrf()).param("draftId", "" + id)
                .param("layout", "EDITORIAL").param("draftTitle", "Updated").param("name", "Sam"))
            .andExpect(redirectedUrl(url));
        assertEquals(1, drafts.list(owner.getId()).size());
        assertEquals("Sam", drafts.find(owner.getId(), id).orElseThrow().content().name());
        mvc.perform(post(url + "/delete").with(user(email)).with(csrf()))
            .andExpect(redirectedUrl("/drafts"));
        mvc.perform(get(url).with(user(email))).andExpect(status().isNotFound());
        assertTrue(drafts.list(owner.getId()).isEmpty());
    }

    @Test
    void draftsBelongOnlyToTheSignedInStudent() throws Exception {
        var owner = student();
        var other = student();
        String email = other.getEmail();
        mvc.perform(get("/drafts")).andExpect(status().is3xxRedirection());
        mvc.perform(post("/drafts").with(user(email)).param("layout", "MODERN"))
            .andExpect(status().isForbidden());
        mvc.perform(post("/drafts").with(user(owner.getEmail())).with(csrf())
                .param("email", email).param("ownerId", other.getId().toString())
                .param("draftTitle", "Private draft").param("layout", "MODERN"))
            .andExpect(status().is3xxRedirection());
        long id = drafts.list(owner.getId()).getFirst().id();
        String url = "/drafts/" + id;
        mvc.perform(get("/drafts").with(user(email)))
            .andExpect(content().string(not(containsString("Private draft"))));
        mvc.perform(get(url).with(user(email))).andExpect(status().isNotFound());
        mvc.perform(post("/drafts").with(user(email)).with(csrf())
                .param("draftId", "" + id).param("layout", "CLASSIC"))
            .andExpect(status().isNotFound());
        mvc.perform(post(url + "/delete").with(user(email)).with(csrf()))
            .andExpect(status().isNotFound());
        mvc.perform(post(url + "/delete").with(user(owner.getEmail())))
            .andExpect(status().isForbidden());
        assertEquals("Private draft", drafts.find(owner.getId(), id).orElseThrow().title());
        assertTrue(drafts.list(other.getId()).isEmpty());
    }
}
