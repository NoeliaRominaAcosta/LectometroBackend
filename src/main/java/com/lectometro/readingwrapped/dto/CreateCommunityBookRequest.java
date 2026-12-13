package com.lectometro.readingwrapped.dto;

import com.lectometro.readingwrapped.validation.ValidOptionalIsbn;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.util.List;

public record CreateCommunityBookRequest(
        @ValidOptionalIsbn
        String isbn,
        @NotBlank(message = "El título es obligatorio") String title,
        @NotBlank(message = "El autor es obligatorio") String author,
        String description,
        @Positive Integer pageCount,
        @Min(value = 1000, message = "publishYear debe ser mayor o igual a 1000")
        @Max(value = 2100, message = "publishYear no puede superar 2100")
        Integer publishYear,
        List<String> genres,
        @Pattern(
                regexp = "^$|^https?://[^\\s]{1,990}$",
                message = "coverUrl debe ser una URL http:// o https:// válida")
        String coverUrl,
        @Valid MarkAsReadDto markAsRead
) {}
