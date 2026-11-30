package com.manga.manga_backend_services.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class GoogleOAuthServiceTests {

    private GoogleOAuthService googleOAuthService;

    @BeforeEach
    void setUp() {
        AuthService authService = mock(AuthService.class);
        googleOAuthService = new GoogleOAuthService(authService, new ObjectMapper());
        ReflectionTestUtils.setField(googleOAuthService, "clientId", "test-client-id.apps.googleusercontent.com");
        ReflectionTestUtils.setField(googleOAuthService, "clientSecret", "test-client-secret");
        ReflectionTestUtils.setField(googleOAuthService, "redirectUri", "http://localhost:8080/api/auth/google/callback");
        ReflectionTestUtils.setField(googleOAuthService, "frontendUrl", "http://localhost:3000");
        ReflectionTestUtils.setField(googleOAuthService, "stateSigningSecret", "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970");
    }

    @Test
    void buildAuthorizeRedirectUrl_returnsGoogleAccountsUrlWithSelectAccount() {
        String url = googleOAuthService.buildAuthorizeRedirectUrl("/payment");

        assertTrue(url.startsWith("https://accounts.google.com/o/oauth2/v2/auth?"));
        assertTrue(url.contains("client_id=test-client-id.apps.googleusercontent.com"));
        assertTrue(url.contains("redirect_uri=http://localhost:8080/api/auth/google/callback")
                || url.contains("redirect_uri=http%3A%2F%2Flocalhost%3A8080%2Fapi%2Fauth%2Fgoogle%2Fcallback"));
        assertTrue(url.contains("response_type=code"));
        assertTrue(url.contains("prompt=select_account"));
        assertTrue(url.contains("state="));
    }

    @Test
    void buildAuthorizeRedirectUrl_whenMissingConfig_redirectsToLoginWithNotConfiguredError() {
        ReflectionTestUtils.setField(googleOAuthService, "clientId", "");

        String url = googleOAuthService.buildAuthorizeRedirectUrl("/");

        assertEquals("http://localhost:3000/login?oauth_error=not_configured", url);
    }

    @Test
    void stateSigningAndVerification_roundTripsValidRedirectAndRejectsTampering() {
        String state = googleOAuthService.createSignedState("/library");

        assertEquals("/library", googleOAuthService.verifyAndExtractRedirectFromState(state));
        assertNull(googleOAuthService.verifyAndExtractRedirectFromState(state + "tampered"));
        assertNull(googleOAuthService.verifyAndExtractRedirectFromState("invalid-state"));
    }

    @Test
    void sanitizeRelativeRedirect_blocksOpenRedirects() {
        assertEquals("/payment", googleOAuthService.sanitizeRelativeRedirect("/payment"));
        assertEquals("/", googleOAuthService.sanitizeRelativeRedirect("https://evil.com"));
        assertEquals("/", googleOAuthService.sanitizeRelativeRedirect("//evil.com"));
        assertEquals("/", googleOAuthService.sanitizeRelativeRedirect(null));
    }

    @Test
    void handleCallback_whenUserCancels_redirectsWithCancelledError() {
        String url = googleOAuthService.handleCallback(null, null, "access_denied");

        assertEquals("http://localhost:3000/login?oauth_error=cancelled", url);
    }
}

