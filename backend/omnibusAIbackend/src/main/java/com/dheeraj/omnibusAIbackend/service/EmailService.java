package com.dheeraj.omnibusAIbackend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class EmailService {

    @Value("${brevo.api.key:}")
    private String apiKey;

    @Value("${brevo.sender.email:}")
    private String senderEmail;

    @Value("${spring.mail.username:}")
    private String smtpUsername;

    private final JavaMailSender mailSender;
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public EmailService(@Autowired(required = false) JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendPasswordResetEmail(String to, String resetLink) {
        String html = """
                <div style="font-family:Arial,sans-serif;max-width:480px;margin:auto">
                  <h2>Reset your OmnibusAI password</h2>
                  <p>We received a request to reset your password. This link expires in 30 minutes.</p>
                  <p><a href="%s" style="background:#2563eb;color:#fff;padding:12px 24px;border-radius:8px;text-decoration:none">Reset Password</a></p>
                  <p style="color:#888;font-size:12px">If you didn't request this, you can safely ignore this email.</p>
                </div>
                """.formatted(resetLink);

        if (apiKey != null && !apiKey.isBlank() && senderEmail != null && !senderEmail.isBlank()) {
            if (apiKey.startsWith("xsmtpsib-")) {
                log.warn("BREVO_API_KEY starts with 'xsmtpsib-' (an SMTP key). Brevo's HTTP API requires an API v3 key starting with 'xkeysib-'.");
            }
            try {
                Map<String, Object> body = Map.of(
                        "sender", Map.of("name", "OmnibusAI", "email", senderEmail),
                        "to", List.of(Map.of("email", to)),
                        "subject", "Reset your OmnibusAI password",
                        "htmlContent", html
                );

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create("https://api.brevo.com/v3/smtp/email"))
                        .header("accept", "application/json")
                        .header("content-type", "application/json")
                        .header("api-key", apiKey)
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() / 100 == 2) {
                    log.info("Password reset email sent via Brevo to {}", to);
                    return;
                }
                log.error("Brevo email failed ({}): {}", response.statusCode(), response.body());
            } catch (Exception e) {
                log.error("Failed to send reset email via Brevo", e);
            }
        }

        if (mailSender != null && smtpUsername != null && !smtpUsername.isBlank()) {
            try {
                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
                helper.setFrom(smtpUsername, "OmnibusAI");
                helper.setTo(to);
                helper.setSubject("Reset your OmnibusAI password");
                helper.setText(html, true);
                mailSender.send(message);
                log.info("Password reset email sent via SMTP to {}", to);
                return;
            } catch (Exception e) {
                log.error("Failed to send reset email via SMTP", e);
            }
        }

        log.warn("Email service failed or is not configured (Brevo / SMTP). Could not send reset email to {}", to);
    }
}
