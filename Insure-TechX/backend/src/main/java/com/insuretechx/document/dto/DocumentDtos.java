package com.insuretechx.document.dto;

import com.insuretechx.common.enums.DocumentCategory;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;

public final class DocumentDtos {

    private DocumentDtos() { }

    public record DocumentRequest(String ownerType, Long ownerId, DocumentCategory category,
                                  String notes, Instant validUntil) { }

    public record DocumentResponse(Long id, String name, DocumentCategory category, String contentType,
                                   Long fileSize, String ownerType, Long ownerId, String reviewStatus,
                                   String uploadedBy, String checksum, String notes, Integer versionNumber,
                                   Instant createdAt, Instant validUntil) { }

    public record ReviewRequest(@NotBlank String reviewStatus, String notes) { }
}
