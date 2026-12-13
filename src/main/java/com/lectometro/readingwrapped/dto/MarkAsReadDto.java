package com.lectometro.readingwrapped.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;

public record MarkAsReadDto(
        Boolean enabled,
        LocalDate dateRead,
        @Min(1) @Max(5) Integer userRating,
        @Pattern(
                regexp = "^(?i)(TO_READ|READING|READ|ABANDONED)$",
                message = "status debe ser TO_READ, READING, READ o ABANDONED")
        String status
) {
    public MarkAsReadDto(Boolean enabled, LocalDate dateRead, Integer userRating) {
        this(enabled, dateRead, userRating, null);
    }
}
