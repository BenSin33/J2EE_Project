package com.manga.manga_backend_services.controller;

import com.manga.manga_backend_services.dto.response.ChapterResponse;
import com.manga.manga_backend_services.dto.response.MangaResponse;
import com.manga.manga_backend_services.service.MangaDexService;
import com.manga.manga_backend_services.service.MangaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping({"/api/v1/mangas", "/api/v1/manga"})
@CrossOrigin(origins = "http://localhost:3000")
@RequiredArgsConstructor
@Tag(name = "Manga", description = "APIs quản lý và truy vấn truyện Manga")
public class MangaController {

    private final MangaService mangaService;
    private final MangaDexService mangaDexService;

    @Operation(summary = "Lấy danh sách truyện mới cập nhật")
    @GetMapping("/recent-updates")
    public ResponseEntity<List<MangaResponse>> getRecentUpdates() {
        return ResponseEntity.ok(mangaService.getRecentUpdates());
    }

    @Operation(summary = "Lấy top 10 truyện thịnh hành nhất")
    @GetMapping("/top-trending")
    public ResponseEntity<List<MangaResponse>> getTopTrending() {
        return ResponseEntity.ok(mangaService.getTopTrending());
    }

    @Operation(summary = "Lấy danh sách thể loại kèm số lượng truyện đã duyệt")
    @GetMapping("/genres")
    public ResponseEntity<List<java.util.Map<String, Object>>> getGenres() {
        return ResponseEntity.ok(mangaService.getGenresWithCount());
    }

    @Operation(summary = "Lấy danh sách truyện có phân trang, tìm kiếm theo tên và lọc theo thể loại")
    @GetMapping
    public ResponseEntity<Page<MangaResponse>> getMangas(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String tag,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int limit
    ) {
        return ResponseEntity.ok(mangaService.getMangas(keyword, tag, page, limit));
    }

    @Operation(summary = "Lấy chi tiết truyện theo ID")
    @GetMapping("/{id}")
    public ResponseEntity<MangaResponse> getMangaById(@PathVariable UUID id) {
        MangaResponse response = mangaService.getMangaById(id);
        if (response == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Lấy danh sách chương của truyện")
    @GetMapping("/{id}/chapters")
    public ResponseEntity<List<ChapterResponse>> getChaptersByMangaId(@PathVariable UUID id) {
        return ResponseEntity.ok(mangaDexService.getChaptersByMangaId(id));
    }

    @Operation(summary = "Proxy ảnh bìa truyện để tránh lỗi chặn hotlink/ORB từ nguồn ngoài")
    @GetMapping("/{id}/cover")
    public ResponseEntity<byte[]> getMangaCover(@PathVariable UUID id) {
        MangaDexService.PageImageData imageData = mangaDexService.getMangaCoverImage(id);
        return ResponseEntity.ok()
                .contentType(imageData.contentType())
                .header(org.springframework.http.HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
                .body(imageData.bytes());
    }
}