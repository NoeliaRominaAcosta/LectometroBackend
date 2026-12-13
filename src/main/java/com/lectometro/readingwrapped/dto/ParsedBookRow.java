package com.lectometro.readingwrapped.dto;

import com.lectometro.readingwrapped.model.ReadingStatus;
import java.time.LocalDate;

public record ParsedBookRow(
        int rowNumber,
        boolean shouldProcess,
        ReadingStatus readingStatus,
        String rawIsbn13,
        String rawIsbn10,
        String title,
        String author,
        Integer pageCount,
        Integer publishYear,
        LocalDate dateRead,
        Integer userRating
) {
    public ParsedBookRow(
            int rowNumber,
            boolean shouldProcess,
            String rawIsbn13,
            String rawIsbn10,
            String title,
            String author,
            Integer pageCount,
            Integer publishYear,
            LocalDate dateRead,
            Integer userRating) {
        this(
                rowNumber,
                shouldProcess,
                ReadingStatus.READ,
                rawIsbn13,
                rawIsbn10,
                title,
                author,
                pageCount,
                publishYear,
                dateRead,
                userRating
        );
    }

    public static ParsedBookRow skipped(int rowNumber) {
        return new ParsedBookRow(rowNumber, false, null, null, null, null, null, null, null, null, null);
    }
}
