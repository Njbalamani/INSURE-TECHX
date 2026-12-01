package com.insuretechx.investigation.entity;

import com.insuretechx.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "investigation_notes")
public class InvestigationNote extends BaseEntity {

    @Column(name = "investigation_id", nullable = false)
    private Long investigationId;

    @Column(length = 120)
    private String author;

    @Column(columnDefinition = "text")
    private String note;

    public Long getInvestigationId() { return investigationId; }
    public void setInvestigationId(Long investigationId) { this.investigationId = investigationId; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
