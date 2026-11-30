
package com.preOrder.canteen.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.preOrder.canteen.exception.BadRequestException;
import com.preOrder.canteen.service.OtpService.Purpose;

@Service
public class EmailService {

    private static final Logger log =
            LoggerFactory.getLogger(EmailService.class);

    private static final HttpClient httpClient =
            HttpClient.newHttpClient();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${BREVO_API_KEY:}")
    private String apiKey;

    @Value("${BREVO_SENDER_EMAIL:}")
    private String fromAddress;

    public void sendOtpEmail(String to, String otp, Purpose purpose) {

        String subject;
        String intro;

        if (purpose == Purpose.REGISTER) {
            subject = "Verify your email - MGM's Canteen";
            intro = "Use this code to verify your email and finish creating your Canteen account:";
        } else {
            subject = "Reset your password - MGM's Canteen";
            intro = "Use this code to reset your Canteen password:";
        }

        if (apiKey == null || apiKey.isBlank()
                || fromAddress == null || fromAddress.isBlank()) {
            throw new IllegalStateException(
                    "Brevo API key or sender email is not configured.");
        }

        String emailText =
                "Hello,\n\n"
                + intro + "\n\n"
                + "        " + otp + "\n\n"
                + "This code is valid for 5 minutes.\n"
                + "If you did not ask for this, you can ignore this email.\n"
                + "Please do not share this code with anyone.\n\n"
                + "MGM's Canteen";

        try {
            Map<String, Object> body = Map.of(
                "sender", Map.of(
                    "name", "MGM's Canteen",
                    "email", fromAddress
                ),
                "to", List.of(
                    Map.of("email", to)
                ),
                "subject", subject,
                "textContent", emailText
            );

            String json = objectMapper.writeValueAsString(body);

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(
                    "https://api.brevo.com/v3/smtp/email"))
                .header("accept", "application/json")
                .header("api-key", apiKey)
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

            HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() < 200
                    || response.statusCode() >= 300) {
                log.error("Brevo email failed. Status: {}, Response: {}",
                        response.statusCode(), response.body());

                throw new BadRequestException(
                    "We could not send the email right now. Check the address and try again."
                );
            }

            log.info("OTP email sent successfully to {}", to);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Brevo email request was interrupted.", e);
            throw new BadRequestException(
                "We could not send the email right now. Please try again."
            );

        } catch (IOException e) {
            log.error("Brevo API request failed.", e);
            throw new BadRequestException(
                "We could not send the email right now. Please try again."
            );
        }
    }
}
