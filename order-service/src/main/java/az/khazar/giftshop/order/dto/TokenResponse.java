package az.khazar.giftshop.order.dto;

public record TokenResponse(String accessToken, String tokenType, long expiresIn) {}
