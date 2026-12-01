package com.insuretechx.underwriting.repository;

import com.insuretechx.underwriting.entity.UnderwritingNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UnderwritingNoteRepository extends JpaRepository<UnderwritingNote, Long> {
    List<UnderwritingNote> findByCaseIdOrderByCreatedAtDesc(Long caseId);
}
