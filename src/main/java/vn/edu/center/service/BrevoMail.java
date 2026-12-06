package vn.edu.center.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class BrevoMail {
    private final ObjectMapper json;
    private final String key;
    private final String sender;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public BrevoMail(ObjectMapper json, @Value("${brevo.api-key:}") String key,
            @Value("${brevo.sender-email:}") String sender) {
        this.json = json;
        this.key = key.strip();
        this.sender = sender.strip();
    }

    public boolean configured() {
        return !key.isEmpty() && !sender.isEmpty();
    }

    public boolean send(String recipient, String subject, String message) {
        try {
            var body = json.writeValueAsString(Map.of(
                    "sender", Map.of("name", "English Center", "email", sender),
                    "to", List.of(Map.of("email", recipient)),
                    "subject", subject, "textContent", message));
            var request = HttpRequest.newBuilder(URI.create("https://api.brevo.com/v3/smtp/email"))
                    .timeout(Duration.ofSeconds(8)).header("Content-Type", "application/json")
                    .header("api-key", key).POST(HttpRequest.BodyPublishers.ofString(body)).build();
            return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 201;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        } catch (java.io.IOException | IllegalArgumentException failure) {
            return false;
        }
    }
}
