package az.khazar.giftshop.order.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
public class NotificationClient {

    private final RestClient rest;

    public NotificationClient(@Value("${app.notification.url}") String notificationUrl) {
        this.rest = RestClient.create(notificationUrl);
    }

    public NotificationResult sendCode(Long orderId, String email) {
        return rest.post().uri("/api/notifications")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("orderId", orderId, "email", email))
                .retrieve()
                .body(NotificationResult.class);
    }
}
