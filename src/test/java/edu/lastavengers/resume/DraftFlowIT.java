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
