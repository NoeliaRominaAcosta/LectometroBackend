package com.lectometro.readingwrapped.catalog;

import org.springframework.util.StringUtils;

public enum ReadingStatus {
    TO_READ,
    READING,
    READ,
    ABANDONED;

    public boolean countsTowardWrapped() {
        return this == READ;
    }

    public static ReadingStatus fromNullable(String raw) {
        if (!StringUtils.hasText(raw)) {
            return READ;
        }
        try {
            return ReadingStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Estado de lectura inválido: '" + raw + "'. Valores permitidos: TO_READ, READING, READ, ABANDONED");
        }
    }
}
