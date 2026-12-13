package com.lectometro.readingwrapped.parser;

import com.lectometro.readingwrapped.dto.ParsedBookRow;
import com.lectometro.readingwrapped.exception.CsvRowParseException;
import com.lectometro.readingwrapped.model.ReadingStatus;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class GoodreadsCsvParser implements CsvFormatParser {

    private static final List<DateTimeFormatter> DATE_FORMATTERS = List.of(
            DateTimeFormatter.ofPattern("yyyy/MM/dd"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("yyyy/M/d")
    );

    @Override
    public String formatCode() {
        return "GOODREADS";
    }

    @Override
    public boolean supportsHeaders(Set<String> headers) {
        return headers.contains("Exclusive Shelf") || headers.contains("Book Id");
    }

    @Override
    public ParsedBookRow parseRecord(int rowNumber, CSVRecord record) throws CsvRowParseException {
        ReadingStatus status = resolveShelfStatus(getSafe(record, "Exclusive Shelf"));
        if (status == null) {
            return ParsedBookRow.skipped(rowNumber);
        }

        String rawIsbn13 = getSafe(record, "ISBN13");
        String rawIsbn10 = getSafe(record, "ISBN");
        String rawIdentifier = cleanDisplayIdentifier(rawIsbn13, rawIsbn10, getSafe(record, "Book Id"));

        LocalDate effectiveDate;
        if (status == ReadingStatus.READ) {
            String rawDateRead = getSafe(record, "Date Read");
            String dateCandidate = StringUtils.hasText(rawDateRead) ? rawDateRead.trim() : "";
            if (!StringUtils.hasText(dateCandidate)) {
                return ParsedBookRow.skipped(rowNumber);
            }
            effectiveDate = parseDate(dateCandidate);
            if (effectiveDate == null) {
                throw new CsvRowParseException(
                        rowNumber,
                        rawIdentifier,
                        "Formato de fecha de lectura inválido: '" + dateCandidate + "'"
                );
            }
        } else {
            // Para TO_READ / READING / ABANDONED usamos Date Added si existe (o fecha actual)
            // para persistir la relación en user_reads sin afectar el cálculo de Wrapped.
            String rawDateAdded = getSafe(record, "Date Added");
            LocalDate parsedAdded = StringUtils.hasText(rawDateAdded) ? parseDate(rawDateAdded.trim()) : null;
            effectiveDate = parsedAdded != null ? parsedAdded : LocalDate.now();
        }

        String title = getSafe(record, "Title");
        String author = getSafe(record, "Author");
        if (!StringUtils.hasText(title)) {
            throw new CsvRowParseException(rowNumber, rawIdentifier, "El título del libro está vacío");
        }

        Integer pages = parsePositiveInt(getSafe(record, "Number of Pages"));
        Integer pubYear = parsePositiveInt(getSafe(record, "Original Publication Year"));
        if (pubYear == null) {
            pubYear = parsePositiveInt(getSafe(record, "Year Published"));
        }
        Integer rating = parseRating(getSafe(record, "My Rating"));

        return new ParsedBookRow(
                rowNumber,
                true,
                status,
                rawIsbn13,
                rawIsbn10,
                title.trim(),
                StringUtils.hasText(author) ? author.trim() : "Autor Desconocido",
                pages,
                pubYear,
                effectiveDate,
                rating
        );
    }

    private ReadingStatus resolveShelfStatus(String rawShelf) {
        if (!StringUtils.hasText(rawShelf)) {
            return null;
        }
        return switch (rawShelf.trim().toLowerCase(Locale.ROOT)) {
            case "read" -> ReadingStatus.READ;
            case "to-read", "to_read" -> ReadingStatus.TO_READ;
            case "currently-reading", "currently_reading", "reading" -> ReadingStatus.READING;
            case "did-not-finish", "did_not_finish", "dnf", "abandoned" -> ReadingStatus.ABANDONED;
            default -> null;
        };
    }

    private LocalDate parseDate(String raw) {
        for (DateTimeFormatter fmt : DATE_FORMATTERS) {
            try {
                return LocalDate.parse(raw, fmt);
            } catch (DateTimeParseException ignored) {
            }
        }
        return null;
    }

    private Integer parsePositiveInt(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        try {
            int val = (int) Double.parseDouble(raw.trim());
            return val > 0 ? val : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer parseRating(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        try {
            int r = (int) Math.round(Double.parseDouble(raw.trim()));
            return (r >= 1 && r <= 5) ? r : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String cleanDisplayIdentifier(String raw13, String raw10, String bookId) {
        String candidate = StringUtils.hasText(raw13) ? raw13 : (StringUtils.hasText(raw10) ? raw10 : bookId);
        if (!StringUtils.hasText(candidate)) {
            return "UNKNOWN";
        }
        return candidate.replace("=", "").replace("\"", "").trim();
    }

    private String getSafe(CSVRecord record, String col) {
        return record.isMapped(col) ? record.get(col) : "";
    }
}
