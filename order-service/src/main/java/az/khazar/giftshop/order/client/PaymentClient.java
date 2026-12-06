package az.khazar.giftshop.order.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;

@Component
public class PaymentClient {

    private final RestClient rest;

    public PaymentClient(@Value("${app.payment.url}") String paymentUrl,
                         @Value("${app.payment.read-timeout}") String readTimeout) {
        // Subtask 6.1: read timeout of 2 seconds
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(1));
        factory.setReadTimeout(Duration.parse(readTimeout));
        this.rest = RestClient.builder().baseUrl(paymentUrl).requestFactory(factory).build();
    }

    public PaymentResult charge(Long orderId, BigDecimal amount) {
        return rest.post().uri("/api/payments")
                .headers(this::forwardToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("orderId", orderId, "amount", amount))
                .retrieve()
                .body(PaymentResult.class);
    }

    public void refund(Long paymentId) {
        rest.post().uri("/api/payments/{id}/refund", paymentId)
                .headers(this::forwardToken)
                .retrieve().toBodilessEntity();
    }

    public void refundByOrder(Long orderId) {
        rest.post().uri("/api/payments/by-order/{id}/refund", orderId)
                .headers(this::forwardToken)
                .retrieve().toBodilessEntity();
    }

    /** Task 9.1: forward the user's token (stored as "credentials" by JwtAuthFilter). */
    private void forwardToken(HttpHeaders headers) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getCredentials() instanceof String token) {
            headers.setBearerAuth(token);
        }
    }
}
