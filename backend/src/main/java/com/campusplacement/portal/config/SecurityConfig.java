package com.campusplacement.portal.config;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.campusplacement.portal.security.JwtAuthFilter;

import jakarta.servlet.http.HttpServletResponse;

/**
 * JWT-based stateless security.
 *
 * Access model:
 *  - /api/auth/login, /api/auth/register, /api/health  public
 *    (register only creates STUDENT accounts unless the caller is already a TPO)
 *  - GET /api/companies/**, GET /api/jobs/**, GET /api/notices/**  public read
 *  - GET /api/students (list) and /api/dashboard/**  TPO only
 *  - GET /api/students/{id}, its recommendations, PUT /api/students/{id}  TPO or that student
 *    (ownership checked in the service layer via CurrentUser)
 *  - All other writes on students/companies/jobs/placements  TPO only
 *  - Applications: students apply/withdraw for themselves only; status updates are TPO only
 *  - Everything else requires a valid token.
 *  Unauthenticated calls get 401 JSON, forbidden calls get 403 JSON.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    @Value("${app.cors.allowed-origins:}")
    private String extraAllowedOrigins;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, e) ->
                                writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                                        "Authentication required. Please log in."))
                        .accessDeniedHandler((request, response, e) ->
                                writeError(response, HttpServletResponse.SC_FORBIDDEN,
                                        "You do not have permission to perform this action.")))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/auth/complete-profile").authenticated()
                        .requestMatchers("/api/auth/login", "/api/auth/register", "/api/health", "/error").permitAll()
                        .requestMatchers("/h2-console/**").permitAll() // only exists when the dev profile enables it
                        .requestMatchers(HttpMethod.GET, "/api/companies/**", "/api/jobs/**", "/api/notices/**").permitAll()
                        .requestMatchers("/api/dashboard/**").hasRole("TPO")
                        .requestMatchers(HttpMethod.GET, "/api/students").hasRole("TPO")
                        .requestMatchers(HttpMethod.GET, "/api/students/*", "/api/students/*/recommendations").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/students/*").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/companies/**", "/api/jobs/**", "/api/placements/**", "/api/students/**").hasRole("TPO")
                        .requestMatchers(HttpMethod.PUT, "/api/companies/**", "/api/jobs/**", "/api/placements/**", "/api/students/**").hasRole("TPO")
                        .requestMatchers(HttpMethod.DELETE, "/api/companies/**", "/api/jobs/**", "/api/placements/**", "/api/students/**").hasRole("TPO")
                        .anyRequest().authenticated())
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin())) // H2 console (dev) uses same-origin frames
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        // Only the local Angular dev server plus explicitly configured origins.
        // (Wildcards such as https://*.vercel.app were removed: they let ANY site on
        // that platform call the API from a browser.)
        List<String> origins = new ArrayList<>(List.of("http://localhost:4200", "http://127.0.0.1:4200"));
        if (extraAllowedOrigins != null && !extraAllowedOrigins.isBlank()) {
            Arrays.stream(extraAllowedOrigins.split(","))
                    .map(String::trim)
                    .map(o -> o.endsWith("/") ? o.substring(0, o.length() - 1) : o)
                    .filter(o -> !o.isEmpty())
                    .forEach(origins::add);
        }
        config.setAllowedOriginPatterns(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        // Auth uses a Bearer header, not cookies, so credentials are not needed.
        config.setAllowCredentials(false);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    private static void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"timestamp\":\"" + Instant.now() + "\",\"status\":" + status
                + ",\"error\":\"" + message + "\"}");
    }

}
