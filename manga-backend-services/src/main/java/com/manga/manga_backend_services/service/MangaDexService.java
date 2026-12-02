package com.manga.manga_backend_services.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.manga.manga_backend_services.dto.request.MangaDexImportRequest;
import com.manga.manga_backend_services.dto.response.ChapterMirrorResponse;
import com.manga.manga_backend_services.dto.response.ChapterResponse;
import com.manga.manga_backend_services.dto.response.MangaDexImportResponse;
import com.manga.manga_backend_services.dto.response.MangaDexSearchResult;
import com.manga.manga_backend_services.dto.response.ReaderChapterResponse;
import com.manga.manga_backend_services.entity.Author;
import com.manga.manga_backend_services.entity.Chapter;
import com.manga.manga_backend_services.entity.ChapterPage;
import com.manga.manga_backend_services.entity.Manga;
import com.manga.manga_backend_services.entity.MangaAuthor;
import com.manga.manga_backend_services.entity.MangaTag;
import com.manga.manga_backend_services.entity.Tag;
import com.manga.manga_backend_services.repository.AuthorRepository;
import com.manga.manga_backend_services.repository.ChapterPageRepository;
import com.manga.manga_backend_services.repository.ChapterRepository;
import com.manga.manga_backend_services.repository.MangaAuthorRepository;
import com.manga.manga_backend_services.repository.MangaRepository;
import com.manga.manga_backend_services.repository.MangaTagRepository;
import com.manga.manga_backend_services.repository.TagRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Slf4j
public class MangaDexService {

    private static final Pattern UUID_PATTERN = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private static final String UPLOADS_BASE = "https://uploads.mangadex.org";
    /** MangaDex giới hạn ~5 request/giây, nghỉ giữa các request phân trang cho an toàn */
    private static final long REQUEST_DELAY_MS = 250;
    private static final int FEED_PAGE_SIZE = 100;
    private static final int MAX_CHAPTERS = 500;
    private static final int MAX_MIRROR_CHAPTERS = 5;

    private final MangaRepository mangaRepository;
    private final ChapterRepository chapterRepository;
    private final ChapterPageRepository chapterPageRepository;
    private final AuthorRepository authorRepository;
    private final MangaAuthorRepository mangaAuthorRepository;
    private final TagRepository tagRepository;
    private final MangaTagRepository mangaTagRepository;
    private final CloudinaryService cloudinaryService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;
    private final RestTemplate restTemplate;

    @Value("${mangadex.api.base-url:https://api.mangadex.org}")
    private String baseUrl;

    @Value("${mangadex.api.user-agent:MangaHub-Crawler/1.0 (contact: student@mangahub.local)}")
    private String userAgent;

    public MangaDexService(
            MangaRepository mangaRepository,
            ChapterRepository chapterRepository,
            ChapterPageRepository chapterPageRepository,
            AuthorRepository authorRepository,
            MangaAuthorRepository mangaAuthorRepository,
            TagRepository tagRepository,
            MangaTagRepository mangaTagRepository,
            CloudinaryService cloudinaryService,
            ObjectMapper objectMapper,
            PlatformTransactionManager transactionManager,
            @Value("${mangadex.api.proxy.host:}") String proxyHost,
            @Value("${mangadex.api.proxy.port:0}") int proxyPort
    ) {
        this.mangaRepository = mangaRepository;
        this.chapterRepository = chapterRepository;
        this.chapterPageRepository = chapterPageRepository;
        this.authorRepository = authorRepository;
        this.mangaAuthorRepository = mangaAuthorRepository;
        this.tagRepository = tagRepository;
        this.mangaTagRepository = mangaTagRepository;
        this.cloudinaryService = cloudinaryService;
        this.objectMapper = objectMapper;
        this.transactionTemplate = new TransactionTemplate(transactionManager);

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(15000);
        factory.setReadTimeout(30000);

        if (proxyHost != null && !proxyHost.trim().isEmpty() && proxyPort > 0) {
            log.info("Configuring MangaDex proxy: {}:{}", proxyHost, proxyPort);
            factory.setProxy(new Proxy(Proxy.Type.HTTP, new InetSocketAddress(proxyHost.trim(), proxyPort)));
        }

        this.restTemplate = new RestTemplate(factory);
    }

    // =====================================================================
    // Tìm kiếm
    // =====================================================================

    /**
     * Tìm kiếm truyện trên MangaDex theo từ khóa
     */
    public List<MangaDexSearchResult> search(String title, int limit) {
        if (title == null || title.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Từ khóa tìm kiếm không được để trống");
        }
        int safeLimit = Math.max(1, Math.min(limit, 30));
        URI uri = UriComponentsBuilder.fromUriString(baseUrl)
                .path("/manga")
                .queryParam("title", "{title}")
                .queryParam("limit", safeLimit)
                .queryParam("includes[]", "cover_art", "author")
                .queryParam("contentRating[]", "safe", "suggestive")
                .queryParam("order[relevance]", "desc")
                .encode()
                .buildAndExpand(title.trim())
                .toUri();

        JsonNode root = getJson(uri, "Không kết nối được MangaDex");
        List<MangaDexSearchResult> results = new ArrayList<>();

        for (JsonNode item : root.path("data")) {
            UUID mangadexId = UUID.fromString(item.path("id").asText());
            JsonNode attributes = item.path("attributes");

            String coverFileName = null;
            String authorName = null;
            for (JsonNode rel : item.path("relationships")) {
                String type = rel.path("type").asText();
                if ("cover_art".equals(type) && rel.has("attributes")) {
                    coverFileName = rel.path("attributes").path("fileName").asText(null);
                } else if ("author".equals(type) && rel.has("attributes") && authorName == null) {
                    authorName = rel.path("attributes").path("name").asText(null);
                }
            }

            List<String> languages = new ArrayList<>();
            for (JsonNode lang : attributes.path("availableTranslatedLanguages")) {
                if (!lang.isNull()) languages.add(lang.asText());
            }

            results.add(MangaDexSearchResult.builder()
                    .mangadexId(mangadexId)
                    .title(extractLocalizedText(attributes.path("title")))
                    .description(extractLocalizedText(attributes.path("description")))
                    .coverImageUrl(buildCoverUrl(mangadexId, coverFileName))
                    .status(attributes.path("status").asText("ongoing"))
                    .originalLanguage(attributes.path("originalLanguage").asText("ja"))
                    .contentRating(attributes.path("contentRating").asText("safe"))
                    .authorName(authorName)
                    .tags(parseTags(attributes).stream().map(ParsedTag::name).toList())
                    .availableLanguages(languages)
                    .importedMangaId(mangaRepository.findByMangadexId(mangadexId).map(Manga::getId).orElse(null))
                    .build());
        }

        return results;
    }

    // =====================================================================
    // Cào truyện
    // =====================================================================

    /**
     * Trích xuất MangaDex UUID từ chuỗi hoặc URL
     */
    public UUID extractMangadexId(String input) {
        if (input == null || input.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "URL hoặc MangaDex ID không được để trống");
        }
        Matcher matcher = UUID_PATTERN.matcher(input.trim());
        if (matcher.find()) {
            return UUID.fromString(matcher.group());
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Không tìm thấy UUID hợp lệ trong: " + input);
    }

    public MangaDexImportResponse importManga(String urlOrId, String language, int maxChapters) {
        return importManga(MangaDexImportRequest.builder()
                .urlOrId(urlOrId)
                .language(language)
                .maxChapters(maxChapters)
                .build());
    }

    /**
     * Cào một bộ truyện (thông tin, tác giả, thể loại, ảnh bìa, danh sách chương) từ MangaDex lưu vào CSDL.
     * Gọi lại với cùng truyện sẽ cập nhật thông tin và bổ sung chương mới (không tạo bản trùng).
     * Toàn bộ việc gọi MangaDex/Cloudinary làm trước, sau đó mới mở transaction ghi DB một lần.
     */
    public MangaDexImportResponse importManga(MangaDexImportRequest request) {
        UUID mangadexId = extractMangadexId(request.getUrlOrId());
        String lang = (request.getLanguage() == null || request.getLanguage().trim().isEmpty())
                ? "vi" : request.getLanguage().trim().toLowerCase();
        // Các trường tuỳ chọn có thể null khi client không gửi (vd. tab cào trong trang Admin)
        int maxChapters = request.getMaxChapters() == null ? 50 : request.getMaxChapters();
        int limitChapters = Math.max(1, Math.min(maxChapters, MAX_CHAPTERS));
        boolean uploadCover = !Boolean.FALSE.equals(request.getUploadCover());
        int requestedMirror = request.getMirrorChapters() == null ? 0 : request.getMirrorChapters();
        List<String> details = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        // 1. Lấy chi tiết truyện
        URI mangaUri = UriComponentsBuilder.fromUriString(baseUrl)
                .path("/manga/{id}")
                .queryParam("includes[]", "cover_art", "author", "artist")
                .encode()
                .buildAndExpand(mangadexId)
                .toUri();
        JsonNode mangaNode = getJson(mangaUri, "Không tải được truyện từ MangaDex").path("data");
        ParsedManga parsed = parseManga(mangadexId, mangaNode);

        // 2. Lấy danh sách chương ĐÚNG theo ngôn ngữ người dùng chọn (KHÔNG tự động fallback sang ngôn ngữ khác)
        FeedResult feed = fetchChapterFeed(mangadexId, lang, limitChapters);
        String chapterLanguage = lang;
        String langLabel = switch (chapterLanguage) {
            case "vi" -> "Tiếng Việt (vi)";
            case "en" -> "Tiếng Anh (en)";
            case "ja" -> "Tiếng Nhật (ja)";
            default -> chapterLanguage;
        };

        int externalOrEmptyCount = 0;
        if (feed.chapters().size() < limitChapters) {
            int rawTotal = countRawChaptersSafe(mangadexId, chapterLanguage);
            externalOrEmptyCount = Math.max(0, rawTotal - feed.totalReadableOnMangaDex());
        }

        List<String> otherAvailableLangs = new ArrayList<>();
        for (JsonNode lNode : mangaNode.path("attributes").path("availableTranslatedLanguages")) {
            if (!lNode.isNull()) {
                String code = lNode.asText("").trim();
                if (!code.isEmpty() && !code.equalsIgnoreCase(chapterLanguage)) {
                    otherAvailableLangs.add(code);
                }
            }
        }

        // 3. Ảnh bìa: upload lên Cloudinary (nếu đã cấu hình), lỗi thì giữ link MangaDex
        String coverUrl = parsed.coverUrl();
        boolean coverOnCloudinary = false;
        Optional<Manga> existing = mangaRepository.findByMangadexId(mangadexId);
        if (parsed.coverFileName() != null && uploadCover) {
            String publicId = coverPublicId(mangadexId, parsed.coverFileName());
            String currentCover = existing.map(Manga::getCoverImageUrl).orElse(null);
            if (currentCover != null && currentCover.contains(publicId)) {
                coverUrl = currentCover;
                coverOnCloudinary = true;
            } else if (cloudinaryService.isEnabled()) {
                try {
                    byte[] bytes = downloadBytes(coverUrl);
                    coverUrl = cloudinaryService.upload(bytes, "covers", publicId, true).secureUrl();
                    coverOnCloudinary = true;
                } catch (Exception e) {
                    log.warn("Upload cover {} lên Cloudinary thất bại: {}", mangadexId, e.getMessage());
                    warnings.add("Không upload được ảnh bìa lên Cloudinary, đang dùng link MangaDex: " + e.getMessage());
                }
            } else {
                warnings.add("Cloudinary chưa được cấu hình, ảnh bìa đang dùng link MangaDex");
            }
        }

        // 4. Ghi vào CSDL trong một transaction
        final String finalCoverUrl = coverUrl;
        final List<ParsedChapter> chapters = feed.chapters();
        SaveResult saved = transactionTemplate.execute(status -> saveImport(parsed, finalCoverUrl, chapters));

        // 4b. Ghi nhật ký rõ số chương hiện hành theo ngôn ngữ đã chọn và giải thích lý do nếu ít hơn số mong muốn
        if (feed.chapters().isEmpty()) {
            if (externalOrEmptyCount > 0) {
                String reason = String.format(
                        "Số chương %s hiện tại có thể cào là 0 chương (MangaDex có %d mục nhưng đều là link ngoài như MangaPlus / giới hạn bản quyền DMCA hoặc 0 trang ảnh).",
                        langLabel, externalOrEmptyCount);
                details.add(reason);
                warnings.add(reason);
            } else {
                String reason = String.format(
                        "Số chương %s hiện tại trên MangaDex có là 0 chương (chưa có bản dịch %s nào khả dụng trên MangaDex).",
                        langLabel, langLabel);
                details.add(reason);
                warnings.add(reason);
            }
            if (!otherAvailableLangs.isEmpty()) {
                String preview = String.join(", ", otherAvailableLangs.stream().limit(8).toList());
                details.add("Gợi ý: Trên MangaDex bộ truyện này có khai báo bản dịch ngôn ngữ khác (" + preview + "). Bạn có thể tự đổi mục 'Ngôn ngữ chương' nếu muốn cào thử.");
            }
            details.add("Hệ thống chỉ lưu thông tin truyện, tác giả, thể loại và ảnh bìa; không tự động chuyển sang ngôn ngữ khác.");
        } else if (saved.chaptersSaved() < limitChapters) {
            if (feed.chapters().size() < limitChapters) {
                details.add(String.format(
                        "Số chương %s hiện tại trên MangaDex có là %d chương hợp lệ (ít hơn mức tối đa %d chương bạn yêu cầu%s%s).",
                        langLabel,
                        feed.chapters().size(),
                        limitChapters,
                        externalOrEmptyCount > 0 ? "; đã bỏ qua " + externalOrEmptyCount + " chương link ngoài/0 trang" : "",
                        feed.skippedDuplicateNumber() > 0 ? "; đã gộp " + feed.skippedDuplicateNumber() + " bản dịch trùng số chương" : ""));
            } else {
                details.add(String.format(
                        "Số chương %s hệ thống lấy về theo giới hạn là %d/%d chương%s.",
                        langLabel,
                        feed.chapters().size(),
                        limitChapters,
                        feed.skippedDuplicateNumber() > 0 ? " (đã gộp " + feed.skippedDuplicateNumber() + " bản dịch trùng số chương)" : ""));
            }
            if (saved.duplicates() > 0) {
                details.add(String.format(
                        "Chống trùng lặp CSDL: %d/%d chương đã tồn tại sẵn trong Database MangaHub nên được giữ nguyên, chỉ thêm mới %d chương.",
                        saved.duplicates(), feed.chapters().size(), saved.chaptersSaved()));
            }
        } else {
            details.add(String.format(
                    "Số chương %s đã cào đủ %d/%d chương theo đúng số lượng tối đa bạn yêu cầu%s.",
                    langLabel,
                    saved.chaptersSaved(),
                    limitChapters,
                    feed.skippedDuplicateNumber() > 0 ? " (đã gộp " + feed.skippedDuplicateNumber() + " bản dịch trùng số chương)" : ""));
        }

        // 5. (Tuỳ chọn) Upload trang ảnh của vài chương đầu lên Cloudinary
        int mirrored = 0;
        int mirrorCount = Math.max(0, Math.min(requestedMirror, MAX_MIRROR_CHAPTERS));
        if (mirrorCount > 0) {
            if (!cloudinaryService.isEnabled()) {
                warnings.add("Cloudinary chưa được cấu hình nên không upload được trang ảnh chương");
            } else {
                for (UUID chapterId : saved.chapterIds().stream().limit(mirrorCount).toList()) {
                    try {
                        mirrorChapterToCloudinary(chapterId);
                        mirrored++;
                    } catch (Exception e) {
                        log.warn("Mirror chương {} thất bại: {}", chapterId, e.getMessage());
                        warnings.add("Upload trang ảnh chương thất bại (" + chapterId + "): " + e.getMessage());
                    }
                }
            }
        }

        int skipped = feed.skipped() + externalOrEmptyCount + saved.duplicates();
        log.info("Cào MangaDex '{}' ({}): lưu mới {}/{} chương ({}), bỏ qua {} chương",
                parsed.title(), mangadexId, saved.chaptersSaved(), limitChapters, chapterLanguage, skipped);

        String summaryMsg = saved.chaptersSaved() > 0
                ? String.format("Đã cào thành công truyện \"%s\": thêm mới %d/%d chương (%s), bỏ qua %d chương.",
                        parsed.title(), saved.chaptersSaved(), limitChapters, chapterLanguage, skipped)
                : (saved.duplicates() > 0
                        ? String.format("Đã cập nhật truyện \"%s\": 0/%d chương mới (đã có sẵn %d chương %s trong Database).",
                                parsed.title(), limitChapters, saved.duplicates(), chapterLanguage)
                        : String.format("Đã lưu thông tin truyện \"%s\", nhưng cào được 0/%d chương (%s) từ MangaDex.",
                                parsed.title(), limitChapters, chapterLanguage));

        return MangaDexImportResponse.builder()
                .mangaId(saved.mangaId())
                .mangadexId(mangadexId)
                .title(parsed.title())
                .coverImageUrl(finalCoverUrl)
                .coverOnCloudinary(coverOnCloudinary)
                .chapterLanguage(chapterLanguage)
                .requestedMaxChapters(limitChapters)
                .availableReadableChapters(feed.chapters().size())
                .chaptersImported(saved.chaptersSaved())
                .chaptersSkipped(skipped)
                .chaptersMirrored(mirrored)
                .tags(parsed.tags().stream().map(ParsedTag::name).toList())
                .authors(parsed.people().stream().map(ParsedPerson::name).distinct().toList())
                .details(details)
                .warnings(warnings)
                .message(summaryMsg)
                .build();
    }

    private SaveResult saveImport(ParsedManga parsed, String coverUrl, List<ParsedChapter> chapters) {
        Manga manga = mangaRepository.findByMangadexId(parsed.mangadexId())
                .orElse(Manga.builder().mangadexId(parsed.mangadexId()).build());

        manga.setTitle(parsed.title());
        manga.setAltTitles(parsed.altTitles());
        manga.setDescription(parsed.description());
        manga.setCoverImageUrl(coverUrl);
        manga.setStatus(parsed.status());
        manga.setOriginalLanguage(parsed.originalLanguage());
        manga.setOriginType(parsed.originType());
        manga.setContentRating(parsed.contentRating());
        if (manga.getApprovalStatus() == null) {
            manga.setApprovalStatus("approved");
        }
        manga = mangaRepository.save(manga);
        UUID mangaId = manga.getId();

        // Tác giả / hoạ sĩ
        for (ParsedPerson person : parsed.people()) {
            Author author = authorRepository.findByMangadexId(person.mangadexId())
                    .or(() -> authorRepository.findByName(person.name()))
                    .orElse(Author.builder().mangadexId(person.mangadexId()).name(person.name()).build());
            if (author.getMangadexId() == null) {
                author.setMangadexId(person.mangadexId());
            }
            author = authorRepository.save(author);
            mangaAuthorRepository.save(MangaAuthor.builder()
                    .mangaId(mangaId)
                    .authorId(author.getId())
                    .role(person.role())
                    .build());
        }

        // Thể loại (tag)
        for (ParsedTag parsedTag : parsed.tags()) {
            Tag tag = tagRepository.findByNameIgnoreCase(parsedTag.name())
                    .orElse(Tag.builder().mangadexId(parsedTag.mangadexId()).name(parsedTag.name()).groupType(parsedTag.group()).build());
            if (tag.getMangadexId() == null) {
                tag.setMangadexId(parsedTag.mangadexId());
            }
            tag = tagRepository.save(tag);
            mangaTagRepository.save(MangaTag.builder().mangaId(mangaId).tagId(tag.getId()).build());
        }

        // Chương: cập nhật chương đã có, bỏ qua chương trùng số với chương khác đã lưu
        Set<String> existingNumbers = new HashSet<>();
        for (Chapter c : chapterRepository.findByMangaId(mangaId)) {
            existingNumbers.add(chapterKey(c.getChapterNumber(), c.getTranslatedLanguage()));
        }

        List<UUID> chapterIds = new ArrayList<>();
        int duplicates = 0;
        for (ParsedChapter pc : chapters) {
            Optional<Chapter> found = chapterRepository.findByMangadexId(pc.mangadexId());
            String key = chapterKey(pc.chapterNumber(), pc.language());
            if (found.isEmpty() && existingNumbers.contains(key)) {
                duplicates++;
                continue;
            }

            Chapter chapter = found.orElse(Chapter.builder().mangadexId(pc.mangadexId()).mangaId(mangaId).build());
            chapter.setMangaId(mangaId);
            chapter.setVolume(pc.volume());
            chapter.setChapterNumber(pc.chapterNumber());
            chapter.setTitle(pc.title());
            chapter.setTranslatedLanguage(pc.language());
            if (!"cloudinary".equals(chapter.getStorageType())) {
                chapter.setStorageType("mangadex_at_home");
            }
            chapter.setStatus("published");
            if (pc.publishAt() != null) {
                chapter.setPublishAt(pc.publishAt());
            }
            chapter = chapterRepository.save(chapter);
            existingNumbers.add(key);
            chapterIds.add(chapter.getId());
        }

        return new SaveResult(mangaId, chapterIds.size(), duplicates, chapterIds);
    }

    /**
     * Lấy toàn bộ feed chương (có phân trang), bỏ chương link ngoài / không có trang / trùng số chương.
     */
    private FeedResult fetchChapterFeed(UUID mangadexId, String lang, int limitChapters) {
        List<ParsedChapter> chapters = new ArrayList<>();
        Set<String> seenNumbers = new HashSet<>();
        int skipped = 0;
        int skippedDuplicates = 0;
        int offset = 0;
        int total = Integer.MAX_VALUE;
        int readableTotal = 0;

        while (chapters.size() < limitChapters && offset < total && offset < 10000) {
            URI feedUri = UriComponentsBuilder.fromUriString(baseUrl)
                    .path("/manga/{id}/feed")
                    .queryParam("translatedLanguage[]", lang)
                    .queryParam("order[volume]", "asc")
                    .queryParam("order[chapter]", "asc")
                    .queryParam("contentRating[]", "safe", "suggestive", "erotica")
                    .queryParam("includeExternalUrl", 0)
                    .queryParam("includeEmptyPages", 0)
                    .queryParam("includeFuturePublishAt", 0)
                    .queryParam("limit", FEED_PAGE_SIZE)
                    .queryParam("offset", offset)
                    .encode()
                    .buildAndExpand(mangadexId)
                    .toUri();

            JsonNode root;
            try {
                root = getJson(feedUri, "Không tải được danh sách chương từ MangaDex");
            } catch (ResponseStatusException e) {
                if (chapters.isEmpty()) throw e;
                log.warn("Dừng phân trang feed của {} tại offset {}: {}", mangadexId, offset, e.getReason());
                break;
            }
            total = root.path("total").asInt(0);
            readableTotal = total;
            JsonNode data = root.path("data");
            if (data.isEmpty()) break;

            for (JsonNode item : data) {
                JsonNode attr = item.path("attributes");
                boolean external = !attr.path("externalUrl").isNull() && !attr.path("externalUrl").asText("").isEmpty();
                boolean unavailable = attr.path("isUnavailable").asBoolean(false);
                int pages = attr.path("pages").asInt(0);
                if (external || unavailable || pages <= 0) {
                    skipped++;
                    continue;
                }

                String chapterNumber = textOrNull(attr.path("chapter"));
                if (chapterNumber == null) chapterNumber = "Oneshot";
                if (!seenNumbers.add(chapterNumber)) {
                    // Nhiều nhóm dịch cùng một chương: giữ bản đầu tiên
                    skipped++;
                    skippedDuplicates++;
                    continue;
                }
                if (chapters.size() >= limitChapters) break;

                OffsetDateTime publishAt = null;
                String publishText = textOrNull(attr.path("publishAt"));
                if (publishText != null) {
                    try {
                        publishAt = OffsetDateTime.parse(publishText);
                    } catch (Exception ignored) {
                        // giữ null, entity sẽ tự dùng thời điểm hiện tại
                    }
                }

                chapters.add(new ParsedChapter(
                        UUID.fromString(item.path("id").asText()),
                        textOrNull(attr.path("volume")),
                        chapterNumber,
                        textOrNull(attr.path("title")),
                        attr.path("translatedLanguage").asText(lang),
                        publishAt
                ));
            }

            offset += FEED_PAGE_SIZE;
            pause();
        }

        return new FeedResult(chapters, readableTotal, skipped, skippedDuplicates);
    }

    /**
     * Đếm tổng số bản đăng chương thô trên MangaDex (gồm cả externalUrl / 0 trang) để giải thích lý do bỏ qua trên UI.
     */
    private int countRawChaptersSafe(UUID mangadexId, String lang) {
        try {
            URI rawUri = UriComponentsBuilder.fromUriString(baseUrl)
                    .path("/manga/{id}/feed")
                    .queryParam("translatedLanguage[]", lang)
                    .queryParam("contentRating[]", "safe", "suggestive", "erotica")
                    .queryParam("includeFuturePublishAt", 0)
                    .queryParam("limit", 1)
                    .encode()
                    .buildAndExpand(mangadexId)
                    .toUri();
            return getJson(rawUri, "Không đếm được tổng chương").path("total").asInt(0);
        } catch (Exception e) {
            return 0;
        }
    }

    // =====================================================================
    // Đọc chương
    // =====================================================================

    /**
     * Lấy danh sách chương (đã xuất bản, bỏ chương nháp của Uploader) của một truyện theo Manga UUID nội bộ
     */
    @Transactional(readOnly = true)
    public List<ChapterResponse> getChaptersByMangaId(UUID mangaId) {
        List<Chapter> chapters = new ArrayList<>(chapterRepository.findByMangaId(mangaId).stream()
                .filter(c -> !"draft".equalsIgnoreCase(c.getStatus()))
                .toList());
        // Sắp xếp theo số chương (1, 2, 3...)
        chapters.sort((a, b) -> {
            try {
                double numA = Double.parseDouble(a.getChapterNumber());
                double numB = Double.parseDouble(b.getChapterNumber());
                return Double.compare(numA, numB);
            } catch (Exception e) {
                return String.valueOf(a.getChapterNumber()).compareTo(String.valueOf(b.getChapterNumber()));
            }
        });

        return chapters.stream().map(c -> ChapterResponse.builder()
                .id(c.getId())
                .mangadexId(c.getMangadexId())
                .mangaId(c.getMangaId())
                .volume(c.getVolume())
                .chapterNumber(c.getChapterNumber())
                .title(c.getTitle())
                .translatedLanguage(c.getTranslatedLanguage())
                .storageType(c.getStorageType())
                .status(c.getStatus())
                .publishAt(c.getPublishAt())
                .createdAt(c.getCreatedAt())
                .build()
        ).toList();
    }

    /**
     * Lấy danh sách trang ảnh của chương.
     * Ưu tiên ảnh đã upload lên Cloudinary, sau đó tới ảnh MangaDex đã lưu, cuối cùng gọi MangaDex@Home để lấy danh sách trang.
     */
    @Transactional
    public ReaderChapterResponse getChapterPages(UUID chapterId) {
        Chapter chapter = chapterRepository.findById(chapterId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chương không tồn tại"));

        List<ChapterPage> existingPages = chapterPageRepository.findByChapterIdOrderByPageNumberAsc(chapterId);

        if (!existingPages.isEmpty()) {
            String hash = chapter.getMangadexHash();
            boolean allOnCloudinary = existingPages.stream().allMatch(p -> p.getS3WebpUrl() != null);
            List<ReaderChapterResponse.Page> pages = existingPages.stream().map(p -> {
                String imgUrl;
                if (p.getS3WebpUrl() != null) {
                    imgUrl = p.getS3WebpUrl();
                } else if ((p.getDataSaverFileName() != null || p.getImageFileName() != null) && hash != null) {
                    imgUrl = String.format("/api/v1/chapters/%s/pages/%d/image", chapterId, p.getPageNumber());
                } else {
                    imgUrl = "/api/v1/reader-demo/images/" + p.getPageNumber();
                }
                return new ReaderChapterResponse.Page(
                        p.getPageNumber(),
                        imgUrl,
                        p.getWidth() != null && p.getWidth() > 0 ? p.getWidth() : 800,
                        p.getHeight() != null && p.getHeight() > 0 ? p.getHeight() : 1100
                );
            }).toList();

            return new ReaderChapterResponse(
                    chapter.getMangaId(),
                    chapter.getId(),
                    chapterTitle(chapter),
                    chapter.getChapterNumber(),
                    allOnCloudinary ? "CLOUDINARY" : "MANGADEX",
                    pages.size(),
                    pages
            );
        }

        // Chương từ MangaDex chưa có trang trong DB: gọi At-Home Server để lấy danh sách trang
        if (chapter.getMangadexId() != null) {
            AtHomeChapter atHome = fetchAtHome(chapter.getMangadexId());

            chapter.setMangadexHash(atHome.hash());
            chapterRepository.save(chapter);

            List<ReaderChapterResponse.Page> pages = new ArrayList<>();
            for (int i = 0; i < atHome.size(); i++) {
                int pageNum = i + 1;
                String dataSaverFile = atHome.dataSaverFile(i);
                String originalFile = atHome.originalFile(i);

                chapterPageRepository.save(ChapterPage.builder()
                        .chapterId(chapterId)
                        .pageNumber(pageNum)
                        .dataSaverFileName(dataSaverFile)
                        .imageFileName(originalFile != null ? originalFile : dataSaverFile)
                        .width(800)
                        .height(1100)
                        .build());

                String imgUrl = String.format("/api/v1/chapters/%s/pages/%d/image", chapterId, pageNum);
                pages.add(new ReaderChapterResponse.Page(pageNum, imgUrl, 800, 1100));
            }

            return new ReaderChapterResponse(
                    chapter.getMangaId(),
                    chapter.getId(),
                    chapterTitle(chapter),
                    chapter.getChapterNumber(),
                    "MANGADEX",
                    pages.size(),
                    pages
            );
        }

        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Chương chưa có nội dung trang");
    }

    public record PageImageData(byte[] bytes, MediaType contentType) {}

    /**
     * Tải ảnh trang truyện từ MangaDex thông qua Backend Proxy (với User-Agent hợp lệ)
     * để trình duyệt hiển thị trực tiếp mà không bị lỗi ERR_BLOCKED_BY_ORB.
     */
    @Transactional(readOnly = true)
    public PageImageData getChapterPageImage(UUID chapterId, int pageNumber) {
        Chapter chapter = chapterRepository.findById(chapterId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chương không tồn tại"));

        List<ChapterPage> existingPages = chapterPageRepository.findByChapterIdOrderByPageNumberAsc(chapterId);
        ChapterPage page = existingPages.stream()
                .filter(p -> p.getPageNumber() != null && p.getPageNumber() == pageNumber)
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy trang " + pageNumber));

        if (page.getS3WebpUrl() != null && !page.getS3WebpUrl().isBlank()) {
            byte[] bytes = downloadBytes(page.getS3WebpUrl());
            return new PageImageData(bytes, MediaType.parseMediaType("image/webp"));
        }

        String hash = chapter.getMangadexHash();
        if (hash == null || hash.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Chương không có hash MangaDex");
        }

        String fileName = page.getDataSaverFileName() != null ? page.getDataSaverFileName() : page.getImageFileName();
        String mode = page.getDataSaverFileName() != null ? "data-saver" : "data";
        String targetUrl = String.format("%s/%s/%s/%s", UPLOADS_BASE, mode, hash, fileName);

        byte[] bytes = downloadBytes(targetUrl);
        MediaType mediaType = MediaType.IMAGE_JPEG;
        if (fileName != null) {
            String lower = fileName.toLowerCase();
            if (lower.endsWith(".png")) mediaType = MediaType.IMAGE_PNG;
            else if (lower.endsWith(".webp")) mediaType = MediaType.parseMediaType("image/webp");
            else if (lower.endsWith(".gif")) mediaType = MediaType.IMAGE_GIF;
        }
        return new PageImageData(bytes, mediaType);
    }

    /**
     * Proxy ảnh bìa MangaDex qua Backend để trình duyệt hiển thị trực tiếp không bị ERR_BLOCKED_BY_ORB.
     */
    @Transactional(readOnly = true)
    public PageImageData getMangaCoverImage(UUID mangaId) {
        Manga manga = mangaRepository.findById(mangaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Truyện không tồn tại"));
        String coverUrl = manga.getCoverImageUrl();
        if (coverUrl == null || coverUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Truyện chưa có ảnh bìa");
        }
        byte[] bytes = downloadBytes(coverUrl);
        MediaType mediaType = MediaType.IMAGE_JPEG;
        String lower = coverUrl.toLowerCase();
        if (lower.endsWith(".png")) mediaType = MediaType.IMAGE_PNG;
        else if (lower.endsWith(".webp")) mediaType = MediaType.parseMediaType("image/webp");
        else if (lower.endsWith(".gif")) mediaType = MediaType.IMAGE_GIF;
        return new PageImageData(bytes, mediaType);
    }

    // =====================================================================
    // Upload trang chương lên Cloudinary
    // =====================================================================

    /**
     * Tải ảnh gốc của từng trang chương từ MangaDex, convert sang WebP và lưu lên Cloudinary.
     * Trang nào đã có link Cloudinary thì bỏ qua (chạy lại được nếu bị lỗi giữa chừng).
     */
    public ChapterMirrorResponse mirrorChapterToCloudinary(UUID chapterId) {
        if (!cloudinaryService.isEnabled()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cloudinary chưa được cấu hình (CLOUDINARY_CLOUD_NAME / CLOUDINARY_API_KEY / CLOUDINARY_API_SECRET)");
        }

        // Đảm bảo đã có danh sách trang + hash trong DB
        getChapterPages(chapterId);
        Chapter chapter = chapterRepository.findById(chapterId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chương không tồn tại"));
        String hash = chapter.getMangadexHash();
        List<ChapterPage> pages = chapterPageRepository.findByChapterIdOrderByPageNumberAsc(chapterId);
        if (hash == null && pages.stream().anyMatch(p -> p.getS3WebpUrl() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chương không phải nguồn MangaDex, không thể upload tự động");
        }

        int uploaded = 0;
        int skipped = 0;
        for (ChapterPage page : pages) {
            if (page.getS3WebpUrl() != null) {
                skipped++;
                continue;
            }
            try {
                String sourceUrl = page.getImageFileName() != null
                        ? String.format("%s/data/%s/%s", UPLOADS_BASE, hash, page.getImageFileName())
                        : String.format("%s/data-saver/%s/%s", UPLOADS_BASE, hash, page.getDataSaverFileName());

                byte[] bytes;
                try {
                    bytes = downloadBytes(sourceUrl);
                } catch (Exception e) {
                    if (page.getDataSaverFileName() == null) throw e;
                    sourceUrl = String.format("%s/data-saver/%s/%s", UPLOADS_BASE, hash, page.getDataSaverFileName());
                    bytes = downloadBytes(sourceUrl);
                }

                CloudinaryService.UploadResult result = cloudinaryService.upload(
                        bytes, "chapters/" + chapterId, String.format("page-%03d", page.getPageNumber()), true);
                page.setS3OriginUrl(sourceUrl);
                page.setS3WebpUrl(result.secureUrl());
                if (result.width() > 0) page.setWidth(result.width());
                if (result.height() > 0) page.setHeight(result.height());
                chapterPageRepository.save(page);
                uploaded++;
                pause();
            } catch (Exception e) {
                log.warn("Không thể upload trang {} của chương {}: {}", page.getPageNumber(), chapterId, e.getMessage());
            }
        }

        chapter.setStorageType("cloudinary");
        chapterRepository.save(chapter);

        return ChapterMirrorResponse.builder()
                .chapterId(chapterId)
                .chapterNumber(chapter.getChapterNumber())
                .totalPages(pages.size())
                .pagesUploaded(uploaded)
                .pagesSkipped(skipped)
                .message(String.format("Đã upload %d/%d trang của chương %s lên Cloudinary",
                        uploaded + skipped, pages.size(), chapter.getChapterNumber()))
                .build();
    }

    // =====================================================================
    // Helpers
    // =====================================================================

    private ParsedManga parseManga(UUID mangadexId, JsonNode mangaNode) {
        JsonNode attributes = mangaNode.path("attributes");
        String title = extractLocalizedText(attributes.path("title"));
        if (title.isBlank()) {
            title = "MangaDex " + mangadexId;
        }

        List<Map<String, String>> altTitles = new ArrayList<>();
        for (JsonNode alt : attributes.path("altTitles")) {
            alt.fields().forEachRemaining(e -> altTitles.add(Map.of(e.getKey(), e.getValue().asText())));
        }

        String coverFileName = null;
        List<ParsedPerson> people = new ArrayList<>();
        for (JsonNode rel : mangaNode.path("relationships")) {
            String type = rel.path("type").asText();
            if ("cover_art".equals(type) && rel.has("attributes")) {
                coverFileName = rel.path("attributes").path("fileName").asText(null);
            } else if (("author".equals(type) || "artist".equals(type)) && rel.has("attributes")) {
                String name = rel.path("attributes").path("name").asText("").trim();
                if (!name.isEmpty()) {
                    people.add(new ParsedPerson(UUID.fromString(rel.path("id").asText()), name, type));
                }
            }
        }

        String originalLanguage = attributes.path("originalLanguage").asText("ja");
        return new ParsedManga(
                mangadexId,
                title,
                altTitles,
                extractLocalizedText(attributes.path("description")),
                attributes.path("status").asText("ongoing"),
                originalLanguage,
                originType(originalLanguage),
                attributes.path("contentRating").asText("safe"),
                coverFileName,
                buildCoverUrl(mangadexId, coverFileName),
                people,
                parseTags(attributes)
        );
    }

    private List<ParsedTag> parseTags(JsonNode attributes) {
        List<ParsedTag> tags = new ArrayList<>();
        for (JsonNode tagNode : attributes.path("tags")) {
            String name = extractLocalizedText(tagNode.path("attributes").path("name")).trim();
            if (name.isEmpty()) continue;
            if (name.length() > 50) name = name.substring(0, 50);
            tags.add(new ParsedTag(
                    UUID.fromString(tagNode.path("id").asText()),
                    name,
                    tagNode.path("attributes").path("group").asText("genre")
            ));
        }
        return tags;
    }

    private AtHomeChapter fetchAtHome(UUID chapterMangadexId) {
        URI uri = UriComponentsBuilder.fromUriString(baseUrl)
                .path("/at-home/server/{id}")
                .encode()
                .buildAndExpand(chapterMangadexId)
                .toUri();
        JsonNode chapterNode = getJson(uri, "Không tải được trang chương từ MangaDex").path("chapter");
        String hash = chapterNode.path("hash").asText(null);
        if (hash == null || hash.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "MangaDex không trả về hash cho chương này");
        }
        List<String> data = new ArrayList<>();
        chapterNode.path("data").forEach(n -> data.add(n.asText()));
        List<String> dataSaver = new ArrayList<>();
        chapterNode.path("dataSaver").forEach(n -> dataSaver.add(n.asText()));
        return new AtHomeChapter(hash, data, dataSaver);
    }

    private HttpHeaders createHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("User-Agent", userAgent);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        return headers;
    }

    private JsonNode getJson(URI uri, String errorPrefix) {
        try {
            ResponseEntity<String> response = restTemplate.exchange(uri, HttpMethod.GET, new HttpEntity<>(createHeaders()), String.class);
            if (response.getBody() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, errorPrefix + ": MangaDex trả về rỗng");
            }
            return objectMapper.readTree(response.getBody());
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, errorPrefix + ": không tồn tại trên MangaDex");
        } catch (HttpClientErrorException.TooManyRequests e) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, errorPrefix + ": MangaDex đang giới hạn tốc độ, thử lại sau ít phút");
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            log.error("{} ({}): {}", errorPrefix, uri, e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, errorPrefix + ": " + e.getMessage());
        }
    }

    private final java.net.http.HttpClient httpClient = java.net.http.HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(15))
            .followRedirects(java.net.http.HttpClient.Redirect.NORMAL)
            .build();

    private byte[] downloadBytes(String url) {
        try {
            java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(java.time.Duration.ofSeconds(30))
                    .header("User-Agent", "MyMangaApp/1.0")
                    .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                    .GET()
                    .build();

            java.net.http.HttpResponse<byte[]> response = httpClient.send(request, java.net.http.HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("HTTP " + response.statusCode());
            }
            String contentType = response.headers().firstValue("content-type").orElse("");
            if (!contentType.isEmpty() && !contentType.toLowerCase().startsWith("image/")) {
                throw new IllegalStateException("MangaDex trả về " + contentType + " thay vì dữ liệu ảnh");
            }
            byte[] body = response.body();
            if (body == null || body.length == 0) {
                throw new IllegalStateException("ảnh rỗng");
            }
            return body;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Không tải được ảnh " + url + ": " + e.getMessage());
        }
    }

    private void pause() {
        try {
            Thread.sleep(REQUEST_DELAY_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String buildCoverUrl(UUID mangadexId, String coverFileName) {
        if (coverFileName == null || coverFileName.isEmpty()) return null;
        return String.format("%s/covers/%s/%s.512.jpg", UPLOADS_BASE, mangadexId, coverFileName);
    }

    private static String coverPublicId(UUID mangadexId, String coverFileName) {
        int dot = coverFileName.lastIndexOf('.');
        String base = dot > 0 ? coverFileName.substring(0, dot) : coverFileName;
        return mangadexId + "_" + base;
    }

    private static String originType(String originalLanguage) {
        if (originalLanguage == null) return "manga";
        return switch (originalLanguage) {
            case "ko" -> "manhwa";
            case "zh", "zh-hk" -> "manhua";
            default -> "manga";
        };
    }

    private static String chapterKey(String chapterNumber, String language) {
        return (chapterNumber == null ? "Oneshot" : chapterNumber) + "|" + language;
    }

    private static String chapterTitle(Chapter chapter) {
        return chapter.getTitle() != null ? chapter.getTitle() : "Chương " + chapter.getChapterNumber();
    }

    private static String textOrNull(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) return null;
        String text = node.asText().trim();
        return text.isEmpty() ? null : text;
    }

    private String extractLocalizedText(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) return "";
        if (node.isTextual()) return node.asText();
        if (node.has("vi") && !node.path("vi").asText().trim().isEmpty()) {
            return node.path("vi").asText();
        }
        if (node.has("en") && !node.path("en").asText().trim().isEmpty()) {
            return node.path("en").asText();
        }
        Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
        if (fields.hasNext()) {
            return fields.next().getValue().asText();
        }
        return "";
    }

    private record ParsedManga(UUID mangadexId, String title, List<Map<String, String>> altTitles, String description,
                               String status, String originalLanguage, String originType, String contentRating,
                               String coverFileName, String coverUrl, List<ParsedPerson> people, List<ParsedTag> tags) {}

    private record ParsedPerson(UUID mangadexId, String name, String role) {}

    private record ParsedTag(UUID mangadexId, String name, String group) {}

    private record ParsedChapter(UUID mangadexId, String volume, String chapterNumber, String title, String language,
                                 OffsetDateTime publishAt) {}

    private record FeedResult(List<ParsedChapter> chapters, int totalReadableOnMangaDex, int skipped, int skippedDuplicateNumber) {}

    private record SaveResult(UUID mangaId, int chaptersSaved, int duplicates, List<UUID> chapterIds) {}

    private record AtHomeChapter(String hash, List<String> data, List<String> dataSaver) {
        int size() {
            return Math.max(data.size(), dataSaver.size());
        }

        String originalFile(int i) {
            return i < data.size() ? data.get(i) : null;
        }

        String dataSaverFile(int i) {
            return i < dataSaver.size() ? dataSaver.get(i) : null;
        }
    }
}
