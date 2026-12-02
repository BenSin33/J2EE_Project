package com.manga.manga_backend_services.repository;

import com.manga.manga_backend_services.entity.Manga;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MangaRepository extends JpaRepository<Manga, UUID>, JpaSpecificationExecutor<Manga> {

    Page<Manga> findByTitleContainingIgnoreCase(String keyword, Pageable pageable);

    Page<Manga> findByApprovalStatusIgnoreCase(String approvalStatus, Pageable pageable);

    Page<Manga> findByApprovalStatusIgnoreCaseAndTitleContainingIgnoreCase(String approvalStatus, String keyword, Pageable pageable);

    @Query(
            value = """
                    SELECT DISTINCT m.* FROM mangas m
                    JOIN manga_tags mt ON mt.manga_id = m.id
                    JOIN tags t ON t.id = mt.tag_id
                    WHERE LOWER(m.approval_status) = 'approved'
                      AND LOWER(t.name) = LOWER(:tagName)
                      AND (:keyword IS NULL OR :keyword = '' OR LOWER(m.title) LIKE LOWER(CONCAT('%', :keyword, '%')))
                    ORDER BY m.created_at DESC
                    """,
            countQuery = """
                    SELECT COUNT(DISTINCT m.id) FROM mangas m
                    JOIN manga_tags mt ON mt.manga_id = m.id
                    JOIN tags t ON t.id = mt.tag_id
                    WHERE LOWER(m.approval_status) = 'approved'
                      AND LOWER(t.name) = LOWER(:tagName)
                      AND (:keyword IS NULL OR :keyword = '' OR LOWER(m.title) LIKE LOWER(CONCAT('%', :keyword, '%')))
                    """,
            nativeQuery = true
    )
    Page<Manga> findApprovedByTagAndOptionalKeyword(
            @Param("tagName") String tagName,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    Optional<Manga> findByMangadexId(UUID mangadexId);

    long countByApprovalStatus(String approvalStatus);

    List<Manga> findAllByOrderByUpdatedAtDesc();

    List<Manga> findAllByApprovalStatusIgnoreCaseOrderByUpdatedAtDesc(String approvalStatus);

    List<Manga> findTop10ByOrderByViewsCountDesc();

    List<Manga> findTop10ByApprovalStatusIgnoreCaseOrderByViewsCountDesc(String approvalStatus);
}