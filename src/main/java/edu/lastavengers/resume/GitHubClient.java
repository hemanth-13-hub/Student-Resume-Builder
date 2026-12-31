package edu.lastavengers.resume;

import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

@Component
@Profile("postgres")
class GitHubClient {
    private final String clientId;
    private final String secret;
    private final String callback;
    private final RestClient http;

    @Autowired
    GitHubClient(@Value("${github.client-id}") String clientId,
                 @Value("${github.client-secret}") String secret,
                 @Value("${github.callback-url}") String callback) {
        this(clientId, secret, callback, clientBuilder());
    }

    private static RestClient.Builder clientBuilder() {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER).build();
        var factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(10));
        return RestClient.builder().requestFactory(factory);
    }

    GitHubClient(String clientId, String secret, String callback, RestClient.Builder builder) {
        this.clientId = clientId;
        this.secret = secret;
        this.callback = callback;
        this.http = builder.defaultHeader("User-Agent", "Student-Resume-Builder")
            .defaultHeader("Accept", "application/json").build();
    }

    boolean configured() {
        return !clientId.isBlank() && !secret.isBlank() && !callback.isBlank();
    }

    URI authorize(String state, String verifier) {
        // GitHub checks the challenge against the private verifier during the token exchange.
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
            return UriComponentsBuilder.fromUriString("https://github.com/login/oauth/authorize")
                .queryParam("client_id", clientId).queryParam("redirect_uri", callback)
                .queryParam("state", state).queryParam("code_challenge_method", "S256")
                .queryParam("code_challenge", Base64.getUrlEncoder().withoutPadding().encodeToString(digest))
                .build().encode().toUri();
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Account(long id, String login) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Token(@JsonProperty("access_token") String value) {}

    Account verify(String code, String verifier) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("client_id", clientId);
        form.add("client_secret", secret);
        form.add("redirect_uri", callback);
        form.add("code", code);
        form.add("code_verifier", verifier);
        Token token = http.post().uri("https://github.com/login/oauth/access_token")
            .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(Token.class);
        if (token == null || token.value() == null || token.value().isBlank()) {
            throw new RestClientException("GitHub did not authorize this connection.");
        }
        Account account = http.get().uri("https://api.github.com/user")
            .headers(headers -> headers.setBearerAuth(token.value())).retrieve().body(Account.class);
        if (account == null || account.id() <= 0 || account.login() == null
                || !account.login().matches("[A-Za-z0-9-]+")) {
            throw new RestClientException("GitHub did not return an account.");
        }
        return account;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Repository(String name, String description, String language,
                              @JsonProperty("private") Boolean hidden, Account owner) {}
    record Project(String name, String description, String language, String link) {}
    record Page(List<Project> projects, boolean more) {}

    Page projects(Account account, int page) {
        // This public endpoint needs no stored access token. Check the stable ID in case a login changes.
        Repository[] repos = http.get().uri("https://api.github.com/users/{login}/repos"
                + "?type=owner&sort=updated&per_page=30&page={page}", account.login(), page)
            .retrieve().body(Repository[].class);
        if (repos == null) throw new RestClientException("Missing repository list.");
        List<Project> projects = Arrays.stream(repos)
            .filter(repo -> Boolean.FALSE.equals(repo.hidden()) && repo.owner() != null
                && repo.owner().id() == account.id() && repo.name() != null
                && repo.name().matches("[A-Za-z0-9_.-]+"))
            .map(repo -> new Project(repo.name(), repo.description(), repo.language(),
                "https://github.com/" + account.login() + "/" + repo.name()))
            .toList();
        return new Page(projects, repos.length == 30);
    }
}
