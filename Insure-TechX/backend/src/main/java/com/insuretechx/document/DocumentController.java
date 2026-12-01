package com.insuretechx.document;

import com.insuretechx.common.ApiResponse;
import com.insuretechx.common.enums.DocumentCategory;
import com.insuretechx.document.dto.DocumentDtos.DocumentResponse;
import com.insuretechx.document.dto.DocumentDtos.ReviewRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/documents")
@CrossOrigin
public class DocumentController {

    private final DocumentService service;

    public DocumentController(DocumentService service) { this.service = service; }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<DocumentResponse> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam String ownerType,
            @RequestParam Long ownerId,
            @RequestParam(required = false) DocumentCategory category,
            @RequestParam(required = false) String notes,
            @RequestParam(required = false) Instant validUntil) {
        return ApiResponse.ok("Document uploaded", service.upload(file, ownerType, ownerId, category, notes, validUntil));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<DocumentResponse>> list(@RequestParam String ownerType, @RequestParam Long ownerId) {
        return ApiResponse.ok(service.list(ownerType, ownerId));
    }

    @GetMapping("/{id}/download")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> download(@PathVariable Long id) {
        DocumentResponse meta = service.get(id);
        String name = meta == null || meta.name() == null ? "document" : meta.name();
        String safeName = name.replaceAll("[\\r\\n\"\\\\]", "_");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeName + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(service.download(id));
    }

    @PatchMapping("/{id}/review")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','UNDERWRITER','CLAIMS_OFFICER')")
    public ApiResponse<DocumentResponse> review(@PathVariable Long id, @Valid @RequestBody ReviewRequest request) {
        return ApiResponse.ok("Review saved", service.review(id, request.reviewStatus(), request.notes()));
    }
}
