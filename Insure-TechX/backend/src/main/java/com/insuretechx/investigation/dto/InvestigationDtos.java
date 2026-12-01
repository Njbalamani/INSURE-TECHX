package com.insuretechx.investigation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

public final class InvestigationDtos {

    private InvestigationDtos() { }

    public record InvestigationResponse(Long id, String caseNumber, Long claimId, Long investigatorId,
                                        String status, String findings, String recommendation,
                                        String evidenceSummary, String decision, Instant startedAt,
                                        Instant decidedAt, Instant closedAt) { }

    public record ChecklistResponse(Long id, Long investigationId, String item, boolean completed,
                                    String notes, String completedBy) { }

    public record NoteResponse(Long id, Long investigationId, String author, String note, Instant createdAt) { }

    public record AssignRequest(@NotNull Long investigatorId) { }
    public record ChecklistRequest(@NotBlank String item) { }
    public record ChecklistUpdateRequest(boolean completed, String notes) { }
    public record NoteRequest(@NotBlank String note) { }
    public record FindingsRequest(@NotBlank String findings, String recommendation, String evidenceSummary) { }
    public record DecisionRequest(@NotBlank String decision) { }
}
