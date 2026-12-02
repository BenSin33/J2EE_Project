package com.manga.manga_backend_services.service;

import com.manga.manga_backend_services.dto.response.MangaResponse;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface MangaService {

    List<MangaResponse> getRecentUpdates();

    List<MangaResponse> getTopTrending();

    Page<MangaResponse> getMangas(String keyword, int page, int limit);

    Page<MangaResponse> getMangas(String keyword, String tag, int page, int limit);

    List<Map<String, Object>> getGenresWithCount();

    MangaResponse getMangaById(UUID id);
}
