package com.insuretechx.document;

import com.insuretechx.audit.Audited;
import com.insuretechx.common.ApiException;
import com.insuretechx.common.enums.DocumentCategory;
import com.insuretechx.claims.repository.ClaimRepository;
import com.insuretechx.document.dto.DocumentDtos.DocumentResponse;
import com.insuretechx.document.entity.Document;
import com.insuretechx.document.repository.DocumentRepository;
import com.insuretechx.identity.repository.UserRepository;
import com.insuretechx.policy.repository.PolicyRepository;
import com.insuretechx.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@Transactional
public class DocumentService {

    private static final long MAX_UPLOAD_BYTES = 15L * 1024 * 1024;
    private static final Set<String> REVIEW_STATUSES =
            Set.of("PENDING", "IN_REVIEW", "APPROVED", "REJECTED", "VERIFIED", "GENERATED");
    private static final Map<String, Set<String>> ALLOWED_UPLOADS = Map.ofEntries(
            Map.entry("pdf", Set.of("application/pdf")),
            Map.entry("png", Set.of("image/png")),
            Map.entry("jpg", Set.of("image/jpeg")),
            Map.entry("jpeg", Set.of("image/jpeg")),
            Map.entry("gif", Set.of("image/gif")),
            Map.entry("webp", Set.of("image/webp")),
            Map.entry("txt", Set.of("text/plain")),
            Map.entry("csv", Set.of("text/csv", "text/plain", "application/vnd.ms-excel")),
            Map.entry("doc", Set.of("application/msword")),
            Map.entry("docx", Set.of("application/vnd.openxmlformats-officedocument.wordprocessingml.document")),
            Map.entry("xls", Set.of("application/vnd.ms-excel")),
            Map.entry("xlsx", Set.of("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")));

    private final DocumentRepository repository;
    private final PolicyRepository policyRepository;
    private final ClaimRepository claimRepository;
    private final UserRepository userRepository;

    public DocumentService(DocumentRepository repository, PolicyRepository policyRepository,
                           ClaimRepository claimRepository, UserRepository userRepository) {
        this.repository = repository;
        this.policyRepository = policyRepository;
        this.claimRepository = claimRepository;
        this.userRepository = userRepository;
    }

    @Audited(action = "DOCUMENT_UPLOADED", entityType = "Document")
    public DocumentResponse upload(MultipartFile file, String ownerType, Long ownerId,
                                   DocumentCategory category, String notes, java.time.Instant validUntil) {
        if (file == null || file.isEmpty()) throw ApiException.badRequest("File must not be empty");
        String name = sanitizeFilename(file.getOriginalFilename());
        validateUpload(file, name);
        assertOwnerAccess(ownerType, ownerId);
        try {
            byte[] bytes = file.getBytes();
            Document document = new Document();
            document.setName(name);
            document.setContentType(file.getContentType());
            document.setFileSize(file.getSize());
            document.setContent(bytes);
            document.setOwnerType(ownerType);
            document.setOwnerId(ownerId);
            document.setCategory(category == null ? DocumentCategory.OTHER : category);
            document.setNotes(notes);
            document.setValidUntil(validUntil);
            document.setUploadedBy(SecurityUtils.currentUsername() == null ? "system" : SecurityUtils.currentUsername());
            document.setChecksum(checksum(bytes));
            return toResponse(repository.save(document));
        } catch (IOException ex) {
            throw ApiException.badRequest("Unable to read uploaded file");
        }
    }

    public DocumentResponse storeGenerated(String name, String content, String ownerType, Long ownerId,
                                           DocumentCategory category) {
        Document document = new Document();
        document.setName(name);
        document.setContentType("text/plain");
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        document.setContent(bytes);
        document.setFileSize((long) bytes.length);
        document.setOwnerType(ownerType);
        document.setOwnerId(ownerId);
        document.setCategory(category);
        document.setReviewStatus("GENERATED");
        document.setUploadedBy(SecurityUtils.currentUsername() == null ? "system" : SecurityUtils.currentUsername());
        document.setChecksum(checksum(bytes));
        return toResponse(repository.save(document));
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> list(String ownerType, Long ownerId) {
        assertOwnerAccess(ownerType, ownerId);
        return repository.findByOwnerTypeAndOwnerId(ownerType, ownerId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public Document findEntity(Long id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Document not found: " + id));
    }

    @Transactional(readOnly = true)
    public byte[] download(Long id) {
        Document document = findEntity(id);
        assertOwnerAccess(document.getOwnerType(), document.getOwnerId());
        return document.getContent();
    }

    @Transactional(readOnly = true)
    public DocumentResponse get(Long id) {
        Document document = findEntity(id);
        assertOwnerAccess(document.getOwnerType(), document.getOwnerId());
        return toResponse(document);
    }

    @Audited(action = "DOCUMENT_REVIEWED", entityType = "Document")
    public DocumentResponse review(Long id, String status, String notes) {
        Document document = findEntity(id);
        String normalized = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (!REVIEW_STATUSES.contains(normalized)) {
            throw ApiException.badRequest("reviewStatus must be one of " + REVIEW_STATUSES);
        }
        document.setReviewStatus(normalized);
        if (notes != null) document.setNotes(notes);
        return toResponse(repository.save(document));
    }

    private void validateUpload(MultipartFile file, String name) {
        if (file.getSize() > MAX_UPLOAD_BYTES) {
            throw ApiException.badRequest("File exceeds the 15 MB upload limit");
        }
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            throw ApiException.badRequest("Uploaded file must have a supported extension");
        }
        String extension = name.substring(dot + 1).toLowerCase(Locale.ROOT);
        Set<String> allowedTypes = ALLOWED_UPLOADS.get(extension);
        if (allowedTypes == null) {
            throw ApiException.badRequest("Unsupported file type: " + extension);
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType();
        contentType = contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
        if (!contentType.isEmpty() && !"application/octet-stream".equals(contentType)
                && !allowedTypes.contains(contentType)) {
            throw ApiException.badRequest("File content type does not match the ." + extension + " extension");
        }
    }

    private String sanitizeFilename(String original) {
        if (original == null || original.isBlank()) return "document";
        String name = original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        name = name.replaceAll("[\\p{Cntrl}\"]", "_").trim();
        return name.isBlank() ? "document" : name;
    }

    private void assertOwnerAccess(String ownerType, Long ownerId) {
        if (!SecurityUtils.isCustomer()) return;
        if (ownerType == null || ownerId == null) {
            throw ApiException.forbidden("Document owner is required");
        }
        Long own = currentCustomerId();
        switch (ownerType.toUpperCase()) {
            case "CUSTOMER" -> {
                if (!own.equals(ownerId)) {
                    throw ApiException.forbidden("Document does not belong to current customer");
                }
            }
            case "POLICY" -> {
                var policy = policyRepository.findById(ownerId)
                        .orElseThrow(() -> ApiException.notFound("Policy not found"));
                if (!own.equals(policy.getCustomerId())) {
                    throw ApiException.forbidden("Document does not belong to current customer");
                }
            }
            case "CLAIM" -> {
                var claim = claimRepository.findById(ownerId)
                        .orElseThrow(() -> ApiException.notFound("Claim not found"));
                if (!own.equals(claim.getCustomerId())) {
                    throw ApiException.forbidden("Document does not belong to current customer");
                }
            }
            default -> throw ApiException.forbidden("Unsupported document owner type");
        }
    }

    private Long currentCustomerId() {
        String username = SecurityUtils.currentUsername();
        if (username == null) throw ApiException.forbidden("Authentication required");
        return userRepository.findByUsernameIgnoreCase(username)
                .map(com.insuretechx.identity.entity.User::getCustomerId)
                .filter(java.util.Objects::nonNull)
                .orElseThrow(() -> ApiException.notFound("No customer profile linked to this user"));
    }

    private String checksum(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            return "unavailable";
        }
    }

    private DocumentResponse toResponse(Document d) {
        return new DocumentResponse(d.getId(), d.getName(), d.getCategory(), d.getContentType(), d.getFileSize(),
                d.getOwnerType(), d.getOwnerId(), d.getReviewStatus(), d.getUploadedBy(), d.getChecksum(),
                d.getNotes(), d.getVersionNumber(), d.getCreatedAt(), d.getValidUntil());
    }
}
