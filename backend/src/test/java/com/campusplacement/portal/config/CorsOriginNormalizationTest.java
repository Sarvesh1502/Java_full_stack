package com.campusplacement.portal.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** CORS_ALLOWED_ORIGINS values copied from an address bar or a shared link must still match. */
class CorsOriginNormalizationTest {

    private static final String FRONTEND = "https://campus-placement-frontend-ckn2.onrender.com";

    @Test
    void keepsAPlainOrigin() {
        assertEquals(FRONTEND, SecurityConfig.normalizeOrigin(FRONTEND));
    }

    @Test
    void stripsTrailingSlashWhitespaceQuotesPathAndQuery() {
        assertEquals(FRONTEND, SecurityConfig.normalizeOrigin(" " + FRONTEND + "/ "));
        assertEquals(FRONTEND, SecurityConfig.normalizeOrigin(FRONTEND + "/?utm_source=chatgpt.com"));
        assertEquals(FRONTEND, SecurityConfig.normalizeOrigin(FRONTEND + "?utm_source=chatgpt.com"));
        assertEquals(FRONTEND, SecurityConfig.normalizeOrigin(FRONTEND + "/login"));
        assertEquals(FRONTEND, SecurityConfig.normalizeOrigin("\"" + FRONTEND + "\""));
    }

    @Test
    void keepsExplicitPortsAndLowercasesHost() {
        assertEquals("http://localhost:4300", SecurityConfig.normalizeOrigin("http://localhost:4300"));
        assertEquals(FRONTEND, SecurityConfig.normalizeOrigin("HTTPS://Campus-Placement-Frontend-CKN2.onrender.com"));
    }

    @Test
    void rejectsValuesThatAreNotHttpOrigins() {
        assertNull(SecurityConfig.normalizeOrigin("campus-placement-frontend-ckn2.onrender.com"));
        assertNull(SecurityConfig.normalizeOrigin("ftp://example.com"));
        assertNull(SecurityConfig.normalizeOrigin("*"));
        assertNull(SecurityConfig.normalizeOrigin(""));
    }

}
