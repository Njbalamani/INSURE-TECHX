package com.insuretechx.underwriting.entity;

import com.insuretechx.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "underwriting_notes")
public class UnderwritingNote extends BaseEntity {

    @Column(name = "case_id", nullable = false)
    private Long caseId;

    @Column(length = 120)
    private String author;

    @Column(columnDefinition = "text")
    private String note;

    public Long getCaseId() { return caseId; }
    public void setCaseId(Long caseId) { this.caseId = caseId; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
