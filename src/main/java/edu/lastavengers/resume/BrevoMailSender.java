package edu.lastavengers.resume;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.mail.MailSendException;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** The free web service can reach a transactional email API over HTTPS. */
@Component
@Profile("render")
final class BrevoMailSender implements MailSender {
    private final RestClient client;

    @Autowired
    BrevoMailSender(@Value("${BREVO_API_KEY}") String key) {
        this(key, clientBuilder());
    }

    private static RestClient.Builder clientBuilder() {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        var factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(8));
        return RestClient.builder().requestFactory(factory);
    }

    BrevoMailSender(String key, RestClient.Builder builder) {
        client = builder.defaultHeader("api-key", key).build();
    }

    @Override
    public void send(SimpleMailMessage... messages) {
        for (var message : messages) {
            var payload = Map.of(
                    "sender", Map.of("name", "Student Résumé Builder", "email", message.getFrom()),
                    "to", List.of(Map.of("email", message.getTo()[0])),
                    "subject", message.getSubject(), "textContent", message.getText());
            try {
                var response = client.post().uri("https://api.brevo.com/v3/smtp/email")
                        .contentType(MediaType.APPLICATION_JSON).body(payload)
                        .retrieve().toBodilessEntity();
                if (response.getStatusCode().is2xxSuccessful()) continue;
            } catch (RestClientException failure) {
                // A provider error can echo personal details. Do not propagate it.
            }
            throw new MailSendException("Account mail delivery failed.");
        }
    }
}
