package com.manga.manga_backend_services.service.impl;

import com.manga.manga_backend_services.dto.response.MangaResponse;
import com.manga.manga_backend_services.entity.Manga;
import com.manga.manga_backend_services.entity.User;
import com.manga.manga_backend_services.repository.MangaRepository;
import com.manga.manga_backend_services.service.MangaService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MangaServiceImpl implements MangaService {

    private static final String STATUS_APPROVED = "approved";

    private final MangaRepository mangaRepository;
    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public List<MangaResponse> getRecentUpdates() {
        return mangaRepository.findAllByApprovalStatusIgnoreCaseOrderByUpdatedAtDesc(STATUS_APPROVED)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    public List<MangaResponse> getTopTrending() {
        return mangaRepository.findTop10ByApprovalStatusIgnoreCaseOrderByViewsCountDesc(STATUS_APPROVED)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    public Page<MangaResponse> getMangas(String keyword, int page, int limit) {
        return getMangas(keyword, null, page, limit);
    }

    @Override
    public Page<MangaResponse> getMangas(String keyword, String tag, int page, int limit) {
        String trimmedKeyword = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;
        String trimmedTag = (tag != null && !tag.trim().isEmpty()) ? tag.trim() : null;

        Page<Manga> pageResult;
        if (trimmedTag != null) {
            Pageable unsortedPageable = PageRequest.of(Math.max(0, page), Math.max(1, limit));
            pageResult = mangaRepository.findApprovedByTagAndOptionalKeyword(trimmedTag, trimmedKeyword, unsortedPageable);
        } else {
            Pageable pageable = PageRequest.of(
                    Math.max(0, page),
                    Math.max(1, limit),
                    Sort.by(Sort.Direction.DESC, "createdAt")
            );
            if (trimmedKeyword != null) {
                pageResult = mangaRepository.findByApprovalStatusIgnoreCaseAndTitleContainingIgnoreCase(
                        STATUS_APPROVED, trimmedKeyword, pageable);
            } else {
                pageResult = mangaRepository.findByApprovalStatusIgnoreCase(STATUS_APPROVED, pageable);
            }
        }

        return pageResult.map(this::mapToResponse);
    }

    @Override
    public List<Map<String, Object>> getGenresWithCount() {
        String sql = """
                SELECT t.id, t.name, t.group_type,
                       COUNT(DISTINCT CASE WHEN LOWER(m.approval_status) = 'approved' THEN m.id END) AS manga_count
                FROM tags t
                LEFT JOIN manga_tags mt ON mt.tag_id = t.id
                LEFT JOIN mangas m ON m.id = mt.manga_id
                GROUP BY t.id, t.name, t.group_type
                ORDER BY manga_count DESC, t.name ASC
                """;
        return jdbcTemplate.query(sql, Map.of(), (rs, rowNum) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", rs.getObject("id"));
            row.put("name", rs.getString("name"));
            row.put("groupType", rs.getString("group_type"));
            row.put("mangaCount", rs.getLong("manga_count"));
            return row;
        });
    }

    @Override
    public MangaResponse getMangaById(UUID id) {
        return mangaRepository.findById(id)
                .filter(this::canViewManga)
                .map(this::mapToResponse)
                .orElse(null);
    }

    private boolean canViewManga(Manga manga) {
        if (STATUS_APPROVED.equalsIgnoreCase(manga.getApprovalStatus())) {
            return true;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return false;
        }
        boolean isStaff = auth.getAuthorities().stream().anyMatch(a -> {
            String role = a.getAuthority();
            return "ROLE_ADMIN".equalsIgnoreCase(role) || "ADMIN".equalsIgnoreCase(role)
                    || "ROLE_MODERATOR".equalsIgnoreCase(role) || "MODERATOR".equalsIgnoreCase(role);
        });
        if (isStaff) {
            return true;
        }
        if (auth.getPrincipal() instanceof User currentUser && manga.getUploaderId() != null) {
            return manga.getUploaderId().equals(currentUser.getId());
        }
        return false;
    }

    private MangaResponse mapToResponse(Manga manga) {
        if (manga == null) {
            return null;
        }
        return MangaResponse.builder()
                .id(manga.getId())
                .mangadexId(manga.getMangadexId())
                .uploaderId(manga.getUploaderId())
                .title(manga.getTitle())
                .altTitles(manga.getAltTitles())
                .description(manga.getDescription())
                .coverImageUrl(manga.getCoverImageUrl())
                .originalLanguage(manga.getOriginalLanguage())
                .originType(manga.getOriginType())
                .status(manga.getStatus())
                .contentRating(manga.getContentRating())
                .viewsCount(manga.getViewsCount())
                .bookmarksCount(manga.getBookmarksCount())
                .ratingScore(manga.getRatingScore())
                .ratingCount(manga.getRatingCount())
                .approvalStatus(manga.getApprovalStatus())
                .rejectionReason(manga.getRejectionReason())
                .createdAt(manga.getCreatedAt())
                .updatedAt(manga.getUpdatedAt())
                .build();
    }
}
