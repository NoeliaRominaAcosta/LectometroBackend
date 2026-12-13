package com.lectometro.readingwrapped.repository;

import com.lectometro.readingwrapped.dto.BookDto;
import com.lectometro.readingwrapped.model.ReadingStatus;
import java.sql.Array;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class BookJdbcRepository {

    private final JdbcTemplate jdbcTemplate;

    public BookJdbcRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final RowMapper<BookDto> BOOK_ROW_MAPPER = new RowMapper<>() {
        @Override
        public BookDto mapRow(ResultSet rs, int rowNum) throws SQLException {
            Array genresArray = rs.getArray("genres");
            List<String> genres = List.of();
            if (genresArray != null) {
                String[] raw = (String[]) genresArray.getArray();
                if (raw != null) {
                    genres = Arrays.asList(raw);
                }
            }
            Timestamp createdTs = rs.getTimestamp("created_at");
            return new BookDto(
                    rs.getObject("id", UUID.class),
                    rs.getString("isbn13"),
                    rs.getString("title"),
                    rs.getString("author"),
                    rs.getString("description"),
                    rs.getObject("page_count") != null ? rs.getInt("page_count") : null,
                    genres,
                    rs.getString("cover_url"),
                    rs.getObject("publish_year") != null ? rs.getInt("publish_year") : null,
                    rs.getBoolean("needs_enrichment"),
                    rs.getString("source"),
                    rs.getObject("created_by_user_id", UUID.class),
                    createdTs != null ? createdTs.toInstant() : Instant.now()
            );
        }
    };

    private static final RowMapper<BookDto> BOOK_WITH_USER_STATUS_ROW_MAPPER = new RowMapper<>() {
        @Override
        public BookDto mapRow(ResultSet rs, int rowNum) throws SQLException {
            BookDto base = BOOK_ROW_MAPPER.mapRow(rs, rowNum);
            String status = rs.getString("user_reading_status");
            Date dateReadSql = rs.getDate("user_date_read");
            LocalDate dateRead = dateReadSql != null ? dateReadSql.toLocalDate() : null;
            Integer rating = rs.getObject("user_rating") != null ? rs.getInt("user_rating") : null;
            return base.withUserStatus(status, dateRead, rating);
        }
    };

    public Optional<BookDto> findById(UUID bookId) {
        List<BookDto> list = jdbcTemplate.query(
                "SELECT * FROM books WHERE id = ?",
                BOOK_ROW_MAPPER,
                bookId
        );
        return list.stream().findFirst();
    }

    public List<Integer> findAffectedYearsForUserAndBook(UUID userId, UUID bookId) {
        return jdbcTemplate.query(
                """
                SELECT DISTINCT EXTRACT(YEAR FROM date_read)::INT AS read_year
                FROM user_reads
                WHERE user_id = ? AND book_id = ?
                """,
                (rs, rowNum) -> rs.getInt("read_year"),
                userId, bookId
        );
    }

    public int deleteUserReadsForBook(UUID userId, UUID bookId) {
        return jdbcTemplate.update(
                "DELETE FROM user_reads WHERE user_id = ? AND book_id = ?",
                userId, bookId
        );
    }

    public Set<Integer> upsertUserBookStatus(
            UUID userId,
            UUID bookId,
            ReadingStatus status,
            LocalDate dateRead,
            Integer userRating,
            Integer pagesRead) {

        LocalDate effectiveDate = dateRead != null ? dateRead : LocalDate.now();
        Integer normalizedRating = userRating != null ? Math.max(1, Math.min(5, userRating)) : null;

        Set<Integer> affectedYears = new LinkedHashSet<>();
        affectedYears.add(effectiveDate.getYear());

        List<ExistingUserRead> existing = jdbcTemplate.query(
                """
                SELECT id, date_read
                FROM user_reads
                WHERE user_id = ? AND book_id = ?
                ORDER BY date_read DESC, id DESC
                LIMIT 1
                """,
                (rs, rowNum) -> new ExistingUserRead(
                        rs.getObject("id", UUID.class),
                        rs.getDate("date_read").toLocalDate()
                ),
                userId, bookId
        );

        if (!existing.isEmpty()) {
            ExistingUserRead latest = existing.getFirst();
            affectedYears.add(latest.dateRead().getYear());
            jdbcTemplate.update(
                    """
                    UPDATE user_reads
                    SET reading_status = ?,
                        user_rating = COALESCE(?, user_rating),
                        pages_read = COALESCE(?, pages_read)
                    WHERE id = ?
                    """,
                    status.name(),
                    normalizedRating,
                    pagesRead,
                    latest.id()
            );
            return affectedYears;
        }

        jdbcTemplate.update(
                """
                INSERT INTO user_reads (id, user_id, book_id, date_read, user_rating, pages_read, reading_status)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (user_id, book_id, date_read) DO UPDATE SET
                    reading_status = EXCLUDED.reading_status,
                    user_rating = COALESCE(EXCLUDED.user_rating, user_reads.user_rating),
                    pages_read = COALESCE(EXCLUDED.pages_read, user_reads.pages_read)
                """,
                UUID.randomUUID(),
                userId,
                bookId,
                Date.valueOf(effectiveDate),
                normalizedRating,
                pagesRead,
                status.name()
        );
        return affectedYears;
    }

    private record ExistingUserRead(UUID id, LocalDate dateRead) {}

    public Optional<BookDto> findByIsbn13(String isbn13) {
        List<BookDto> list = jdbcTemplate.query(
                "SELECT * FROM books WHERE isbn13 = ?",
                BOOK_ROW_MAPPER,
                isbn13
        );
        return list.stream().findFirst();
    }

    public List<BookDto> findUserBooksByStatus(UUID userId, ReadingStatus status, int limit) {
        if (status == null) {
            return jdbcTemplate.query(
                    """
                    SELECT b.*,
                           ur.reading_status AS user_reading_status,
                           ur.date_read AS user_date_read,
                           ur.user_rating AS user_rating
                    FROM books b
                    JOIN LATERAL (
                        SELECT reading_status, date_read, user_rating
                        FROM user_reads
                        WHERE user_id = ? AND book_id = b.id
                        ORDER BY date_read DESC, id DESC
                        LIMIT 1
                    ) ur ON TRUE
                    ORDER BY ur.date_read DESC, b.created_at DESC
                    LIMIT ?
                    """,
                    BOOK_WITH_USER_STATUS_ROW_MAPPER,
                    userId, limit
            );
        }
        return jdbcTemplate.query(
                """
                SELECT b.*,
                       ur.reading_status AS user_reading_status,
                       ur.date_read AS user_date_read,
                       ur.user_rating AS user_rating
                FROM books b
                JOIN LATERAL (
                    SELECT reading_status, date_read, user_rating
                    FROM user_reads
                    WHERE user_id = ? AND book_id = b.id
                    ORDER BY date_read DESC, id DESC
                    LIMIT 1
                ) ur ON TRUE
                WHERE ur.reading_status = ?
                ORDER BY ur.date_read DESC, b.created_at DESC
                LIMIT ?
                """,
                BOOK_WITH_USER_STATUS_ROW_MAPPER,
                userId, status.name(), limit
        );
    }

    public List<BookDto> searchByTitleOrAuthor(String query, int limit) {
        return searchByTitleOrAuthor(query, limit, null);
    }

    public List<BookDto> searchByTitleOrAuthor(String query, int limit, UUID userId) {
        String trimmed = query == null ? "" : query.trim();
        if (trimmed.isEmpty()) {
            if (userId != null) {
                return jdbcTemplate.query(
                        """
                        SELECT b.*,
                               ur.reading_status AS user_reading_status,
                               ur.date_read AS user_date_read,
                               ur.user_rating AS user_rating
                        FROM books b
                        LEFT JOIN LATERAL (
                            SELECT reading_status, date_read, user_rating
                            FROM user_reads
                            WHERE user_id = ? AND book_id = b.id
                            ORDER BY date_read DESC, id DESC
                            LIMIT 1
                        ) ur ON TRUE
                        ORDER BY b.created_at DESC
                        LIMIT ?
                        """,
                        BOOK_WITH_USER_STATUS_ROW_MAPPER,
                        userId, limit
                );
            }
            return jdbcTemplate.query(
                    "SELECT * FROM books ORDER BY created_at DESC LIMIT ?",
                    BOOK_ROW_MAPPER,
                    limit
            );
        }
        String escapedLower = escapeLikeWildcards(trimmed.toLowerCase());
        String escapedUpper = escapeLikeWildcards(trimmed.toUpperCase());
        String pattern = "%" + escapedLower + "%";
        String isbnPattern = escapedUpper + "%";
        if (userId != null) {
            return jdbcTemplate.query(
                    """
                    SELECT b.*,
                           ur.reading_status AS user_reading_status,
                           ur.date_read AS user_date_read,
                           ur.user_rating AS user_rating
                    FROM books b
                    LEFT JOIN LATERAL (
                        SELECT reading_status, date_read, user_rating
                        FROM user_reads
                        WHERE user_id = ? AND book_id = b.id
                        ORDER BY date_read DESC, id DESC
                        LIMIT 1
                    ) ur ON TRUE
                    WHERE LOWER(b.title) LIKE ? ESCAPE '\\'
                       OR LOWER(b.author) LIKE ? ESCAPE '\\'
                       OR b.isbn13 LIKE ? ESCAPE '\\'
                    ORDER BY b.created_at DESC
                    LIMIT ?
                    """,
                    BOOK_WITH_USER_STATUS_ROW_MAPPER,
                    userId, pattern, pattern, isbnPattern, limit
            );
        }
        return jdbcTemplate.query(
                """
                SELECT * FROM books
                WHERE LOWER(title) LIKE ? ESCAPE '\\'
                   OR LOWER(author) LIKE ? ESCAPE '\\'
                   OR isbn13 LIKE ? ESCAPE '\\'
                ORDER BY created_at DESC
                LIMIT ?
                """,
                BOOK_ROW_MAPPER,
                pattern, pattern, isbnPattern, limit
        );
    }

    private static String escapeLikeWildcards(String raw) {
        return raw.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    public record UserYear(UUID userId, int year) {}

    /**
     * Obtiene un lote de libros pendientes de enriquecimiento (PENDING_RETRY / needs_enrichment = TRUE)
     * priorizando los nunca intentados o los intentados hace más tiempo para evitar starvation.
     */
    public List<BookDto> findBooksNeedingEnrichment(int limit) {
        return jdbcTemplate.query(
                """
                SELECT * FROM books
                WHERE needs_enrichment = TRUE
                ORDER BY last_enrichment_attempt_at ASC NULLS FIRST, created_at ASC
                LIMIT ?
                """,
                BOOK_ROW_MAPPER,
                limit
        );
    }

    /**
     * Registra un intento fallido de re-enriquecimiento para desplazar el libro al final de la cola
     * y evitar que libros persistentemente fallidos bloqueen a los demás.
     */
    public void recordEnrichmentRetryAttempt(UUID bookId) {
        jdbcTemplate.update(
                """
                UPDATE books
                SET enrichment_retry_count = enrichment_retry_count + 1,
                    last_enrichment_attempt_at = CURRENT_TIMESTAMP
                WHERE id = ? AND needs_enrichment = TRUE
                """,
                bookId
        );
    }

    /**
     * Devuelve los pares (user_id, year) que poseen lecturas del libro indicado,
     * para invalidar y recalcular sus Wrapped tras completar el enriquecimiento.
     */
    public List<UserYear> findAffectedUserYearsByBookId(UUID bookId) {
        return jdbcTemplate.query(
                """
                SELECT DISTINCT user_id, EXTRACT(YEAR FROM date_read)::INT AS read_year
                FROM user_reads
                WHERE book_id = ?
                """,
                (rs, rowNum) -> new UserYear(rs.getObject("user_id", UUID.class), rs.getInt("read_year")),
                bookId
        );
    }

    /**
     * Upsert atómico con COALESCE para completar solo campos vacíos sin pisar portadas o descripciones existentes.
     * Si el libro estaba en fallback (genres = ['General Fiction'] o ['Fiction']) y llega enriquecimiento real
     * desde OPEN_LIBRARY o COMMUNITY, actualiza los géneros y metadatos enriquecidos.
     */
    public BookDto upsertBook(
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
            UUID createdByUserId) {

        UUID newId = UUID.randomUUID();
        String[] genresArr = (genres == null || genres.isEmpty())
                ? new String[]{"Fiction"}
                : genres.toArray(new String[0]);

        return jdbcTemplate.queryForObject(
                """
                INSERT INTO books (
                    id, isbn13, title, author, description, page_count,
                    genres, cover_url, publish_year, needs_enrichment, source, created_by_user_id
                ) VALUES (
                    ?, ?, ?, ?, ?, ?,
                    ?, ?, ?, ?, ?, ?
                )
                ON CONFLICT (isbn13) DO UPDATE SET
                    title = COALESCE(NULLIF(books.title, ''), EXCLUDED.title),
                    author = COALESCE(NULLIF(books.author, ''), EXCLUDED.author),
                    description = COALESCE(books.description, EXCLUDED.description),
                    page_count = CASE
                        WHEN books.source = 'CSV_FALLBACK' AND books.page_count = 250 AND EXCLUDED.page_count IS NOT NULL THEN EXCLUDED.page_count
                        ELSE COALESCE(books.page_count, EXCLUDED.page_count)
                    END,
                    genres = CASE
                        WHEN books.genres IS NULL OR array_length(books.genres, 1) IS NULL THEN EXCLUDED.genres
                        WHEN books.source = 'CSV_FALLBACK' AND EXCLUDED.source IN ('OPEN_LIBRARY', 'COMMUNITY') THEN EXCLUDED.genres
                        ELSE books.genres
                    END,
                    cover_url = COALESCE(books.cover_url, EXCLUDED.cover_url),
                    publish_year = COALESCE(books.publish_year, EXCLUDED.publish_year),
                    needs_enrichment = CASE
                        WHEN books.needs_enrichment = FALSE THEN FALSE
                        ELSE EXCLUDED.needs_enrichment
                    END,
                    last_enrichment_attempt_at = CASE
                        WHEN books.needs_enrichment = TRUE AND EXCLUDED.needs_enrichment = FALSE THEN CURRENT_TIMESTAMP
                        ELSE books.last_enrichment_attempt_at
                    END,
                    source = CASE
                        WHEN books.source = 'COMMUNITY' THEN 'COMMUNITY'
                        WHEN books.source = 'OPEN_LIBRARY' THEN 'OPEN_LIBRARY'
                        ELSE EXCLUDED.source
                    END
                RETURNING *
                """,
                BOOK_ROW_MAPPER,
                newId,
                isbn13,
                title,
                author,
                description,
                pageCount,
                genresArr,
                coverUrl,
                publishYear,
                needsEnrichment,
                source,
                createdByUserId
        );
    }
}
