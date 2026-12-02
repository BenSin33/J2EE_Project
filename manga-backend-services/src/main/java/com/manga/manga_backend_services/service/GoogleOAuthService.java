package com.manga.manga_backend_services.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.manga.manga_backend_services.dto.response.AuthResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Xử lý luồng chuẩn Google OAuth 2.0 Authorization Code Redirect Flow:
 * Frontend (/login) -> Backend (/api/auth/google/authorize) -> Google (accounts.google.com)
 * -> Backend (/api/auth/google/callback) -> đổi code lấy token & userinfo -> cấp JWT
 * -> chuyển hướng về Frontend (/auth/google/callback#token=...).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class GoogleOAuthService {

    private static final String GOOGLE_AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String GOOGLE_TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String GOOGLE_USERINFO_URL = "https://www.googleapis.com/oauth2/v3/userinfo";
    private static final long STATE_TTL_SECONDS = 600L; // 10 phút

    private final AuthService authService;
    private final ObjectMapper objectMapper;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${google.client-id:}")
    private String clientId;

    @Value("${google.client-secret:}")
    private String clientSecret;

    @Value("${google.redirect-uri:http://localhost:8080/api/auth/google/callback}")
    private String redirectUri;

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    @Value("${application.security.jwt.secret-key:404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970}")
    private String stateSigningSecret;

    public boolean isConfigured() {
        return clientId != null && !clientId.isBlank()
                && clientSecret != null && !clientSecret.isBlank();
    }

    public String getRedirectUri() {
        return redirectUri;
    }

    /**
     * Xây dựng URL chuyển hướng sang màn hình chọn tài khoản Google (accounts.google.com).
     * Nếu chưa điền GOOGLE_CLIENT_ID / GOOGLE_CLIENT_SECRET thì trả về URL báo lỗi rõ ràng trên trang /login.
     */
    public String buildAuthorizeRedirectUrl(String requestedRedirect) {
        String safeRedirect = sanitizeRelativeRedirect(requestedRedirect);
        if (!isConfigured()) {
            log.warn("Google OAuth2 chưa được cấu hình (thiếu GOOGLE_CLIENT_ID hoặc GOOGLE_CLIENT_SECRET).");
            return buildFrontendErrorUrl("not_configured");
        }

        String state = createSignedState(safeRedirect);

        return UriComponentsBuilder.fromUriString(GOOGLE_AUTH_URL)
                .queryParam("client_id", clientId.trim())
                .queryParam("redirect_uri", redirectUri.trim())
                .queryParam("response_type", "code")
                .queryParam("scope", "openid email profile")
                .queryParam("access_type", "offline")
                .queryParam("prompt", "select_account")
                .queryParam("state", state)
                .build()
                .encode()
                .toUriString();
    }

    /**
     * Xử lý callback từ Google sau khi người dùng chọn tài khoản và xác nhận.
     * Trả về URL chuyển hướng cuối cùng về Frontend.
     */
    public String handleCallback(String code, String state, String error) {
        if (error != null && !error.isBlank()) {
            log.info("Người dùng hủy hoặc Google trả về lỗi OAuth2: {}", error);
            String errorCode = "access_denied".equalsIgnoreCase(error) ? "cancelled" : "google_error";
            return buildFrontendErrorUrl(errorCode);
        }

        if (!isConfigured()) {
            return buildFrontendErrorUrl("not_configured");
        }

        String redirectAfterLogin = verifyAndExtractRedirectFromState(state);
        if (redirectAfterLogin == null) {
            log.warn("Tham số state OAuth2 không hợp lệ hoặc đã hết hạn.");
            return buildFrontendErrorUrl("invalid_state");
        }

        if (code == null || code.isBlank()) {
            log.warn("Callback Google OAuth2 không có authorization code.");
            return buildFrontendErrorUrl("missing_code");
        }

        try {
            RestTemplate restTemplate = new RestTemplate();

            // Bước 1: Đổi authorization code lấy access_token & id_token từ Google
            HttpHeaders tokenHeaders = new HttpHeaders();
            tokenHeaders.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

            MultiValueMap<String, String> tokenForm = new LinkedMultiValueMap<>();
            tokenForm.add("code", code);
            tokenForm.add("client_id", clientId.trim());
            tokenForm.add("client_secret", clientSecret.trim());
            tokenForm.add("redirect_uri", redirectUri.trim());
            tokenForm.add("grant_type", "authorization_code");

            ResponseEntity<String> tokenRes = restTemplate.postForEntity(
                    GOOGLE_TOKEN_URL,
                    new HttpEntity<>(tokenForm, tokenHeaders),
                    String.class
            );

            if (!tokenRes.getStatusCode().is2xxSuccessful() || tokenRes.getBody() == null) {
                log.error("Đổi mã code với Google thất bại: HTTP {}", tokenRes.getStatusCode());
                return buildFrontendErrorUrl("exchange_failed");
            }

            JsonNode tokenJson = objectMapper.readTree(tokenRes.getBody());
            String accessToken = tokenJson.path("access_token").asText(null);
            if (accessToken == null || accessToken.isBlank()) {
                log.error("Phản hồi Google Token không chứa access_token.");
                return buildFrontendErrorUrl("exchange_failed");
            }

            // Bước 2: Dùng access_token lấy thông tin hồ sơ đã xác thực từ Google UserInfo API
            HttpHeaders userInfoHeaders = new HttpHeaders();
            userInfoHeaders.setBearerAuth(accessToken);

            ResponseEntity<String> userInfoRes = restTemplate.exchange(
                    GOOGLE_USERINFO_URL,
                    HttpMethod.GET,
                    new HttpEntity<>(userInfoHeaders),
                    String.class
            );

            if (!userInfoRes.getStatusCode().is2xxSuccessful() || userInfoRes.getBody() == null) {
                log.error("Lấy thông tin hồ sơ Google thất bại: HTTP {}", userInfoRes.getStatusCode());
                return buildFrontendErrorUrl("userinfo_failed");
            }

            JsonNode profile = objectMapper.readTree(userInfoRes.getBody());
            String email = profile.path("email").asText(null);
            String name = profile.path("name").asText(null);
            String picture = profile.path("picture").asText(null);
            String sub = profile.path("sub").asText(null);

            if (email == null || email.isBlank()) {
                log.error("Hồ sơ Google không trả về địa chỉ email.");
                return buildFrontendErrorUrl("missing_email");
            }

            // Bước 3: Đồng bộ tài khoản vào Supabase PostgreSQL & phát hành JWT MangaHub
            AuthResponse auth = authService.syncAndIssueGoogleAuth(email, name, picture, sub);
            log.info("Đăng nhập Google OAuth2 Redirect thành công cho email: {}", email);

            // Bước 4: Truyền JWT qua URL Fragment (#token=...) về Frontend để không lộ lên server logs
            String baseFrontend = stripTrailingSlash(frontendUrl);
            String encodedToken = URLEncoder.encode(auth.getToken(), StandardCharsets.UTF_8);
            String encodedRedirect = URLEncoder.encode(redirectAfterLogin, StandardCharsets.UTF_8);
            return baseFrontend + "/auth/google/callback#token=" + encodedToken + "&redirect=" + encodedRedirect;
        } catch (org.springframework.security.authentication.LockedException e) {
            log.warn("Từ chối Google OAuth2 callback vì tài khoản đang bị khóa: {}", e.getMessage());
            return buildFrontendErrorUrl("banned");
        } catch (Exception e) {
            log.error("Lỗi trong quá trình xử lý Google OAuth2 callback: {}", e.getMessage(), e);
            return buildFrontendErrorUrl("exchange_failed");
        }
    }

    String createSignedState(String safeRedirect) {
        byte[] nonceBytes = new byte[12];
        secureRandom.nextBytes(nonceBytes);
        String nonce = HexFormat.of().formatHex(nonceBytes);
        long issuedAt = Instant.now().getEpochSecond();
        String payload = issuedAt + "|" + nonce + "|" + safeRedirect;
        String encodedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        String signature = signHmacSha256(encodedPayload);
        return encodedPayload + "." + signature;
    }

    String verifyAndExtractRedirectFromState(String state) {
        if (state == null || state.isBlank() || !state.contains(".")) {
            return null;
        }
        String[] parts = state.split("\\.", 2);
        if (parts.length != 2) {
            return null;
        }
        String encodedPayload = parts[0];
        String providedSig = parts[1];
        String expectedSig = signHmacSha256(encodedPayload);
        if (!MessageDigest.isEqual(
                providedSig.getBytes(StandardCharsets.UTF_8),
                expectedSig.getBytes(StandardCharsets.UTF_8))) {
            return null;
        }

        try {
            String payload = new String(Base64.getUrlDecoder().decode(encodedPayload), StandardCharsets.UTF_8);
            String[] fields = payload.split("\\|", 3);
            if (fields.length != 3) {
                return null;
            }
            long issuedAt = Long.parseLong(fields[0]);
            long age = Instant.now().getEpochSecond() - issuedAt;
            if (age < -30 || age > STATE_TTL_SECONDS) {
                return null;
            }
            return sanitizeRelativeRedirect(fields[2]);
        } catch (Exception e) {
            return null;
        }
    }

    String sanitizeRelativeRedirect(String redirect) {
        if (redirect == null || redirect.isBlank()) {
            return "/";
        }
        String trimmed = redirect.trim();
        // Chỉ cho phép đường dẫn tương đối nội bộ (chống Open Redirect)
        if (!trimmed.startsWith("/") || trimmed.startsWith("//") || trimmed.contains("\\")) {
            return "/";
        }
        return trimmed;
    }

    private String buildFrontendErrorUrl(String errorCode) {
        return stripTrailingSlash(frontendUrl) + "/login?oauth_error="
                + URLEncoder.encode(errorCode, StandardCharsets.UTF_8);
    }

    private String stripTrailingSlash(String url) {
        if (url == null || url.isBlank()) {
            return "http://localhost:3000";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private String signHmacSha256(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec = new SecretKeySpec(stateSigningSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(keySpec);
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        } catch (Exception e) {
            throw new IllegalStateException("Không thể ký tham số state OAuth2", e);
        }
    }
}

