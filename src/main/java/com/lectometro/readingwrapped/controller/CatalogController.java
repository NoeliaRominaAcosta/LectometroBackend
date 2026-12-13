package com.lectometro.readingwrapped.controller;

import com.lectometro.readingwrapped.dto.BookDto;
import com.lectometro.readingwrapped.dto.CreateCommunityBookRequest;
import com.lectometro.readingwrapped.exception.UnauthorizedException;
import com.lectometro.readingwrapped.model.ReadingStatus;
import com.lectometro.readingwrapped.security.UserContextResolver;
import com.lectometro.readingwrapped.service.CatalogService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/catalog/books")
@ConditionalOnProperty(name = "app.api.enabled", havingValue = "true", matchIfMissing = true)
public class CatalogController {

    private final CatalogService catalogService;
    private final UserContextResolver userContextResolver;

    public CatalogController(CatalogService catalogService, UserContextResolver userContextResolver) {
        this.catalogService = catalogService;
        this.userContextResolver = userContextResolver;
    }

    @GetMapping("/search")
    public List<BookDto> searchBooks(
            @RequestParam(name = "q", defaultValue = "") String query,
            @RequestHeader(value = "X-User-Id", required = false) String xUserId,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        UUID userId = resolveOptionalUserId(xUserId, authorization);
        return catalogService.searchBooks(query, userId);
    }

    @GetMapping("/my-library")
    public List<BookDto> getUserLibraryByStatus(
            @RequestParam(name = "status", required = false) String statusParam,
            @RequestHeader(value = "X-User-Id", required = false) String xUserId,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        UUID userId = userContextResolver.resolveUserId(xUserId, authorization);
        ReadingStatus status = (!StringUtils.hasText(statusParam) || "ALL".equalsIgnoreCase(statusParam.trim()))
                ? null
                : ReadingStatus.fromNullable(statusParam);
        return catalogService.getUserBooksByStatus(userId, status);
    }

    private UUID resolveOptionalUserId(String xUserId, String authorization) {
        if (!StringUtils.hasText(xUserId) && !StringUtils.hasText(authorization)) {
            return null;
        }
        try {
            return userContextResolver.resolveUserId(xUserId, authorization);
        } catch (UnauthorizedException e) {
            return null;
        }
    }

    public record CoverUploadUrlRequest(
            String bookId,
            @NotBlank(message = "contentType es obligatorio") String contentType,
            @Positive @Max(value = 1048576, message = "fileSizeBytes no puede superar 1 MB") long fileSizeBytes
    ) {}

    @PostMapping("/cover-upload-url")
    @ResponseStatus(HttpStatus.CREATED)
    public CatalogService.CoverUploadUrlResponse requestCoverUploadUrl(
            @RequestHeader(value = "X-User-Id", required = false) String xUserId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody CoverUploadUrlRequest request) {
        userContextResolver.resolveUserId(xUserId, authorization);
        return catalogService.generateCoverUploadUrl(
                request.bookId(), request.contentType(), request.fileSizeBytes());
    }

    public record UpdateReadingStatusRequest(
            @NotBlank(message = "status es obligatorio")
            @Pattern(
                    regexp = "^(?i)(TO_READ|READING|READ|ABANDONED)$",
                    message = "status debe ser TO_READ, READING, READ o ABANDONED")
            String status,
            LocalDate dateRead,
            @Min(1) @Max(5) Integer userRating
    ) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookDto createCommunityBook(
            @RequestHeader(value = "X-User-Id", required = false) String xUserId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody CreateCommunityBookRequest request) {

        UUID userId = userContextResolver.resolveUserId(xUserId, authorization);
        return catalogService.createCommunityBook(userId, request);
    }

    @PatchMapping("/{bookId}/status")
    public BookDto updateReadingStatus(
            @PathVariable UUID bookId,
            @RequestHeader(value = "X-User-Id", required = false) String xUserId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody UpdateReadingStatusRequest request) {

        UUID userId = userContextResolver.resolveUserId(xUserId, authorization);
        ReadingStatus status = ReadingStatus.fromNullable(request.status());
        return catalogService.updateBookReadingStatus(
                userId,
                bookId,
                status,
                request.dateRead(),
                request.userRating()
        );
    }

    @DeleteMapping("/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCommunityBook(
            @PathVariable UUID bookId,
            @RequestHeader(value = "X-User-Id", required = false) String xUserId,
            @RequestHeader(value = "Authorization", required = false) String authorization) {

        UUID userId = userContextResolver.resolveUserId(xUserId, authorization);
        catalogService.deleteCommunityBook(userId, bookId);
    }
}
