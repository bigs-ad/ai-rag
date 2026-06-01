package com.example.ragdemo.repository;

import com.example.ragdemo.model.RagDocument;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentRepository extends JpaRepository<RagDocument, Long> {
}
