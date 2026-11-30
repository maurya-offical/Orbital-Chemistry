package com.orbitalchemistry.dto;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;

public final class OfferDtos {
    private OfferDtos() {}

    public record OfferRequest(
            @NotBlank(message = "Headline is required") @Size(max = 200) String title,
            @Size(max = 1000, message = "Message must be 1000 characters or fewer") String message,
            @Size(max = 40, message = "Button text must be 40 characters or fewer") String buttonText,
            Long courseId,
            @Pattern(regexp = "^[A-Za-z0-9_-]*$", message = "Coupon code can use letters, numbers, - and _ only") @Size(max = 30) String couponCode,
            boolean active,
            LocalDate startsAt,
            LocalDate endsAt,
            @Size(max = 400000, message = "Image is too large") String thumbnail) {}

    public record OfferView(Long id, String title, String message, String buttonText, Long courseId,
                            String couponCode, boolean active, LocalDate startsAt, LocalDate endsAt, Instant updatedAt, String thumbnail) {}
}
