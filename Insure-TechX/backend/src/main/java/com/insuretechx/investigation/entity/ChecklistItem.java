package com.insuretechx.investigation.entity;

import com.insuretechx.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "investigation_checklist")
public class ChecklistItem extends BaseEntity {

    @Column(name = "investigation_id", nullable = false)
    private Long investigationId;

    @Column(nullable = false, length = 250)
    private String item;

    @Column(nullable = false)
    private boolean completed;

    @Column(columnDefinition = "text")
    private String notes;

    @Column(name = "completed_by", length = 120)
    private String completedBy;

    public Long getInvestigationId() { return investigationId; }
    public void setInvestigationId(Long investigationId) { this.investigationId = investigationId; }
    public String getItem() { return item; }
    public void setItem(String item) { this.item = item; }
    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean completed) { this.completed = completed; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getCompletedBy() { return completedBy; }
    public void setCompletedBy(String completedBy) { this.completedBy = completedBy; }
}
