package edu.lastavengers.resume;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class BrevoMailSenderTest {
    @Test
    void usesTransactionalEndpointAndTreatsRedirectsOrQuotaErrorsAsFailures() {
        var builder = RestClient.builder();
        var api = MockRestServiceServer.bindTo(builder).build();
        var mail = new BrevoMailSender("sample-key", builder);
        var message = new SimpleMailMessage();
        message.setFrom("sender@example.org");
        message.setTo("student@example.org");
        message.setSubject("Account confirmation");
        message.setText("Sample code");
        String endpoint = "https://api.brevo.com/v3/smtp/email";
        api.expect(requestTo(endpoint)).andExpect(method(HttpMethod.POST))
                .andExpect(header("api-key", "sample-key"))
                .andExpect(jsonPath("$.sender.email").value("sender@example.org"))
                .andExpect(jsonPath("$.to[0].email").value("student@example.org"))
                .andExpect(jsonPath("$.textContent").value("Sample code"))
                .andRespond(withStatus(HttpStatus.CREATED));
        api.expect(requestTo(endpoint)).andRespond(withStatus(HttpStatus.FOUND));
        api.expect(requestTo(endpoint)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                .body("student@example.org"));
        mail.send(message);
        assertThrows(MailSendException.class, () -> mail.send(message));
        var failure = assertThrows(MailSendException.class, () -> mail.send(message));
        assertFalse(failure.toString().contains("student@example.org"));
        api.verify();
    }
}
