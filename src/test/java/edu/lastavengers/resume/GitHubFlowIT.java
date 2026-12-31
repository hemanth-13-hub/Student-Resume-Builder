package edu.lastavengers.resume;

import java.net.URI;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres")
@Transactional
class GitHubFlowIT {
    @TestConfiguration
    static class FakeGitHub {
        final RestClient.Builder builder = RestClient.builder();
        final MockRestServiceServer api = MockRestServiceServer.bindTo(builder).build();

        @Bean
        @Primary
        GitHubClient testClient() {
            return new GitHubClient("test-client", "dummy-secret",
                "http://127.0.0.1:8080/github/callback", builder);
        }
    }

    @Autowired FakeGitHub fake;
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    final MockHttpSession session = new MockHttpSession();
    String student;

    String newStudent() {
        return users.saveAndFlush(new UserAccount(UUID.randomUUID() + "@example.org",
            UUID.randomUUID().toString(), encoder)).getEmail();
    }

    @BeforeEach
    void setup() {
        fake.api.reset();
        student = newStudent();
    }

    private String start() throws Exception {
        String location = mvc.perform(post("/github/connect").session(session).with(user(student)).with(csrf()))
            .andExpect(status().isSeeOther()).andReturn().getResponse().getRedirectedUrl();
        assertEquals("github.com", URI.create(location).getHost());
        var params = UriComponentsBuilder.fromUriString(location).build().getQueryParams();
        assertEquals("S256", params.getFirst("code_challenge_method"));
        assertEquals(43, params.getFirst("code_challenge").length());
        assertFalse(location.contains("dummy-secret"));
        assertFalse(params.containsKey("scope"));
        return params.getFirst("state");
    }

    @Test
    void linksOnlyTheCurrentStudentAndListsOnlyPublicOwnedRepositories() throws Exception {
        fake.api.expect(requestTo("https://github.com/login/oauth/access_token"))
            .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers.content()
                .string(containsString("code_verifier=")))
            .andRespond(withSuccess("{\"access_token\":\"test-token\"}", MediaType.APPLICATION_JSON));
        fake.api.expect(requestTo("https://api.github.com/user")).andExpect(header("Authorization", "Bearer test-token"))
            .andRespond(withSuccess("{\"id\":7,\"login\":\"example\"}", MediaType.APPLICATION_JSON));
        fake.api.expect(requestTo("https://api.github.com/users/example/repos?type=owner&sort=updated&per_page=30&page=1"))
            .andExpect(headerDoesNotExist("Authorization"))
            .andRespond(withSuccess("""
                [{"owner":{"id":7},"private":false,"name":"Library","language":"Java","description":"Book search"},
                 {"owner":{"id":7},"private":true,"name":"Hidden"},
                 {"owner":{"id":8},"private":false,"name":"Different-owner"}]
                """, MediaType.APPLICATION_JSON));
        String state = start();
        mvc.perform(get("/github/callback").session(session).with(user(student)).param("code", "ok").param("state", state))
            .andExpect(redirectedUrl("/github/result")).andExpect(flash().attribute("linkedLogin", "example"));
        mvc.perform(get("/github/result").session(session).with(user(student)))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(containsString("@example")));
        mvc.perform(get("/github/projects").with(user(student)))
            .andExpect(jsonPath("$.projects.length()").value(1))
            .andExpect(jsonPath("$.projects[0].link").value("https://github.com/example/Library"))
            .andExpect(jsonPath("$.projects[0].language").value("Java"));
        mvc.perform(get("/github/projects").with(user(newStudent())))
            .andExpect(jsonPath("$.projects.length()").value(0));
        mvc.perform(post("/github/disconnect").with(user(student)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/github/projects").with(user(student))).andExpect(jsonPath("$.projects.length()").value(0));
        fake.api.verify();
    }

    @Test
    void loginCsrfStateAndCancellationAreEnforced() throws Exception {
        mvc.perform(get("/github/projects")).andExpect(status().is3xxRedirection());
        mvc.perform(post("/github/connect").with(user(student))).andExpect(status().isForbidden());
        mvc.perform(post("/github/disconnect").with(user(student))).andExpect(status().isForbidden());
        String state = start();
        mvc.perform(get("/github/callback").session(session).with(user(student)).param("state", "wrong"))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/github/callback").session(session).with(user(student)).param("state", state)
                .param("error", "access_denied")).andExpect(redirectedUrl("/github/result"));
        mvc.perform(get("/github/callback").session(session).with(user(student)).param("state", state)
                .param("code", "replay")).andExpect(status().isBadRequest());
        mvc.perform(get("/github/projects").with(user(student))).andExpect(jsonPath("$.projects.length()").value(0));
        fake.api.verify();
    }
}
