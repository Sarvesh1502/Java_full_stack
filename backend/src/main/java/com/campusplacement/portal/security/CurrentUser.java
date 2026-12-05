package com.campusplacement.portal.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Small helper for reading the caller's identity (set by {@link JwtAuthFilter})
 * inside services/controllers, so ownership rules ("a student may only touch
 * their own records") are enforced on the server, not just hidden in the UI.
 */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    public static boolean isAuthenticated() {
        Authentication auth = authentication();
        return auth != null && auth.isAuthenticated() && auth.getDetails() instanceof JwtUserDetails;
    }

    public static boolean isTpo() {
        Authentication auth = authentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_TPO".equals(a.getAuthority()));
    }

    public static String email() {
        Authentication auth = authentication();
        return auth == null ? null : auth.getName();
    }

    /** The student profile linked to the caller's account, or null (TPO / unlinked student). */
    public static Long studentId() {
        Authentication auth = authentication();
        if (auth != null && auth.getDetails() instanceof JwtUserDetails details) {
            return details.studentId();
        }
        return null;
    }

    /** Allows TPOs, or the student whose profile id matches. Throws 403 otherwise. */
    public static void requireTpoOrStudent(Long studentId) {
        if (isTpo()) {
            return;
        }
        Long own = studentId();
        if (own == null || studentId == null || !own.equals(studentId)) {
            throw new AccessDeniedException("You can only access your own student records");
        }
    }

    /** Extra information carried on the Authentication object. */
    public record JwtUserDetails(String role, Long studentId) {
    }

}
