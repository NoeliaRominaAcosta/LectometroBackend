package com.lectometro.readingwrapped.catalog;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record BookDto(
        UUID id,
        String isbn13,
        String title,
        String author,
        String description,
        Integer pageCount,
        List<String> genres,
        String coverUrl,
        Integer publishYear,
        boolean needsEnrichment,
        String source,
        UUID createdByUserId,
        Instant createdAt,
        String userReadingStatus,
        LocalDate userDateRead,
        Integer userRating
) {
    public BookDto(
            UUID id,
            String isbn13,
            String title,
            String author,
            String description,
            Integer pageCount,
            List<String> genres,
            String coverUrl,
            Integer publishYear,
            boolean needsEnrichment,
            String source,
            UUID createdByUserId,
            Instant createdAt) {
        this(
                id,
                isbn13,
                title,
                author,
                description,
                pageCount,
                genres,
                coverUrl,
                publishYear,
                needsEnrichment,
                source,
                createdByUserId,
                createdAt,
                null,
                null,
                null
        );
    }

    public BookDto withUserStatus(String status, LocalDate dateRead, Integer rating) {
        return new BookDto(
                id,
                isbn13,
                title,
                author,
                description,
                pageCount,
                genres,
                coverUrl,
                publishYear,
                needsEnrichment,
                source,
                createdByUserId,
                createdAt,
                status,
                dateRead,
                rating
        );
    }
}
