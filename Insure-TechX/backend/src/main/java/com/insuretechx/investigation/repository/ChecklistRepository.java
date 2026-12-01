package com.insuretechx.investigation.repository;

import com.insuretechx.investigation.entity.ChecklistItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChecklistRepository extends JpaRepository<ChecklistItem, Long> {
    List<ChecklistItem> findByInvestigationIdOrderById(Long investigationId);
}
