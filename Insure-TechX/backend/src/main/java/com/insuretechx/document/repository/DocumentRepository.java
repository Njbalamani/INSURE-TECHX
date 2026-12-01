package com.insuretechx.document.repository;

import com.insuretechx.document.entity.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DocumentRepository extends JpaRepository<Document, Long> {

    List<Document> findByOwnerTypeAndOwnerId(String ownerType, Long ownerId);

    @Query("select d.id, d.name, d.category, d.contentType, d.fileSize, d.ownerType, d.ownerId, " +
            "d.reviewStatus, d.uploadedBy, d.createdAt, d.versionNumber from Document d " +
            "where d.ownerType = :ownerType and d.ownerId = :ownerId order by d.createdAt desc")
    List<Object[]> findMetadata(@Param("ownerType") String ownerType, @Param("ownerId") Long ownerId);
}
