package com.mytrackify.config;

import jakarta.servlet.DispatcherType;
import com.mytrackify.security.JwtAuthFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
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
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    // S4502 reviewed: CSRF needs ambient credentials (cookies). This API is stateless and
    // authenticates only via the Authorization: Bearer header, which browsers never attach cross-site.
    // Revisit if auth ever moves to cookies.
    @SuppressWarnings("java:S4502")
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // Missing/expired/invalid token -> 401 (default is 403), so the frontend logs the user out.
            .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .authorizeHttpRequests(auth -> auth
                // The notification stream (SSE) finishes on an async dispatch; the original request
                // was already authenticated, and stateless sessions can't re-authenticate the dispatch.
                .dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()
                .requestMatchers(
                    "/api/v1/auth/**",
                    "/h2-console/**", // only registered in the dev profile
                    "/actuator/health/**",
                    "/actuator/info",
                    // Scraped by Prometheus; nginx/ingress only route /api, so it isn't reachable from outside
                    "/actuator/prometheus",
                    "/error"
                ).permitAll()
                .requestMatchers("/actuator/**").hasAuthority("ROLE_SYSTEM_ADMIN")
                // Admin dashboard — coarse role gate; fine-grained checks live in @RequireAdminPermission
                // (e.g. MODERATORs may POST flag/request-revision, ASSOCIATEs may POST notifications).
                .requestMatchers("/api/v1/admin/system/**", "/api/v1/admin/roles/**")
                    .hasAuthority("ROLE_SYSTEM_ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/v1/admin/**")
                    .hasAuthority("ROLE_SYSTEM_ADMIN")
                .requestMatchers("/api/v1/admin/**")
                    .hasAnyAuthority("ROLE_SYSTEM_ADMIN", "ROLE_DIRECTOR", "ROLE_ASSOCIATE", "ROLE_MODERATOR")
                .anyRequest().authenticated()
            )
            .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin())) // For H2 console
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of("http://localhost:3000", "http://localhost:5173"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
