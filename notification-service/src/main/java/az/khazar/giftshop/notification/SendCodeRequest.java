package az.khazar.giftshop.notification;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SendCodeRequest(@NotNull Long orderId, @NotBlank @Email String email) {}
