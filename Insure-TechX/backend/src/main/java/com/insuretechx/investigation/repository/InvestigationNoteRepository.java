package com.insuretechx.investigation.repository;

import com.insuretechx.investigation.entity.InvestigationNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InvestigationNoteRepository extends JpaRepository<InvestigationNote, Long> {
    List<InvestigationNote> findByInvestigationIdOrderByCreatedAtDesc(Long investigationId);
}
