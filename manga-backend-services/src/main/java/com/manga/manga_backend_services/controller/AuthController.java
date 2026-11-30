package com.manga.manga_backend_services.controller;

import com.manga.manga_backend_services.dto.request.ForgotPasswordRequest;
import com.manga.manga_backend_services.dto.request.GoogleLoginRequest;
import com.manga.manga_backend_services.dto.request.LoginRequest;
import com.manga.manga_backend_services.dto.request.RegisterRequest;
import com.manga.manga_backend_services.dto.request.ResetPasswordRequest;
import com.manga.manga_backend_services.dto.response.AuthResponse;
import com.manga.manga_backend_services.entity.User;
import com.manga.manga_backend_services.service.AuthService;
import com.manga.manga_backend_services.service.GoogleOAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication & Security", description = "APIs Đăng nhập, Đăng ký, Đăng nhập Google, và Quên mật khẩu qua Email")
public class AuthController {

    private final AuthService authService;
    private final GoogleOAuthService googleOAuthService;

    @PostMapping("/register")
    @Operation(summary = "Đăng ký tài khoản mới và gửi email chào mừng")
    public ResponseEntity<AuthResponse> register(
            @Valid @RequestBody RegisterRequest request
    ) {
        return ResponseEntity.ok(authService.register(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Đăng nhập bằng Username hoặc Email")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request
    ) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/google")
    @Operation(summary = "Đăng nhập bằng tài khoản Google (ID Token / OAuth2)")
    public ResponseEntity<AuthResponse> loginWithGoogle(
            @RequestBody GoogleLoginRequest request
    ) {
        return ResponseEntity.ok(authService.loginWithGoogle(request));
    }

    @GetMapping("/google/status")
    @Operation(summary = "Kiểm tra trạng thái cấu hình Google OAuth2 Redirect")
    public ResponseEntity<Map<String, Object>> googleOAuthStatus() {
        return ResponseEntity.ok(Map.of(
                "configured", googleOAuthService.isConfigured(),
                "redirectUri", googleOAuthService.getRedirectUri()
        ));
    }

    @GetMapping("/google/authorize")
    @Operation(summary = "Chuyển hướng người dùng sang trang xác thực Google OAuth 2.0 (accounts.google.com)")
    public ResponseEntity<Void> googleAuthorize(
            @RequestParam(value = "redirect", required = false, defaultValue = "/") String redirect
    ) {
        String targetUrl = googleOAuthService.buildAuthorizeRedirectUrl(redirect);
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, URI.create(targetUrl).toString())
                .build();
    }

    @GetMapping("/google/callback")
    @Operation(summary = "Tiếp nhận mã xác thực từ Google, cấp JWT và chuyển hướng về trang web ban đầu")
    public ResponseEntity<Void> googleCallback(
            @RequestParam(value = "code", required = false) String code,
            @RequestParam(value = "state", required = false) String state,
            @RequestParam(value = "error", required = false) String error
    ) {
        String targetUrl = googleOAuthService.handleCallback(code, state, error);
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, URI.create(targetUrl).toString())
                .build();
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Yêu cầu mã OTP đặt lại mật khẩu gửi về Email")
    public ResponseEntity<Map<String, String>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request
    ) {
        return ResponseEntity.ok(authService.forgotPassword(request));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Xác nhận mã OTP và đổi mật khẩu mới")
    public ResponseEntity<Map<String, String>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request
    ) {
        return ResponseEntity.ok(authService.resetPassword(request));
    }

    @GetMapping("/me")
    @Operation(summary = "Lấy thông tin người dùng hiện tại (kèm số dư xu và gói VIP)")
    public ResponseEntity<AuthResponse> getCurrentUser(
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(AuthResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .role(user.getRole())
                .avatarUrl(user.getAvatarUrl())
                .coins(user.getCoins() != null ? user.getCoins() : 0L)
                .isVip(user.getIsVip() != null ? user.getIsVip() : false)
                .authProvider(user.getAuthProvider() != null ? user.getAuthProvider() : "LOCAL")
                .build());
    }
}
