package com.example.eoffice.config;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.beans.factory.annotation.Value;

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String ADMIN = "ADMIN";
    private static final String CLERK = "CLERK";

    /** Danh mục dùng chung: ai đăng nhập cũng được xem. */
    private static final String[] CATALOG_PATHS = {
            "/api/document-books/**",
            "/api/document-types/**",
            "/api/organs/**"
    };

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .cors(Customizer.withDefaults())
                // SPA: token nằm trong cookie XSRF-TOKEN, Angular gửi lại qua header X-XSRF-TOKEN
                .csrf(csrf -> csrf.spa())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/login", "/api/auth/csrf", "/api/health", "/error").permitAll()
                        //.requestMatchers("/api/users/**").hasRole("ADMIN") //dung cho phan quyen
                        // Quản trị hệ thống: chỉ ADMIN
                        .requestMatchers("/api/admin/**", "/api/users/**", "/api/roles/**").hasRole(ADMIN)
                        // Phòng ban: ai đăng nhập cũng được xem (GET), chỉ ADMIN được thêm / sửa / xóa
                        .requestMatchers(HttpMethod.POST, "/api/departments/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/api/departments/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/api/departments/**").hasRole(ADMIN)

                        // Danh mục: ADMIN + CLERK
                        .requestMatchers(HttpMethod.POST, CATALOG_PATHS).hasAnyRole(ADMIN, CLERK)
                        .requestMatchers(HttpMethod.PUT, CATALOG_PATHS).hasAnyRole(ADMIN, CLERK)
                        .requestMatchers(HttpMethod.DELETE, CATALOG_PATHS).hasAnyRole(ADMIN, CLERK)

                        // Văn bản đến: các bước của Văn thư
                        .requestMatchers(HttpMethod.GET, "/api/incoming-documents/next-arrival-number")
                                .hasAnyRole(ADMIN, CLERK)
                        // (cho ý kiến / bút phê đã được kiểm tra theo "người đang xử lý" trong service)
                        .requestMatchers(HttpMethod.POST,
                                "/api/incoming-documents",
                                "/api/incoming-documents/*/attachment",
                                "/api/incoming-documents/*/paper-directives",
                                "/api/incoming-documents/*/submit-chief",
                                "/api/incoming-documents/*/dispatch",
                                "/api/incoming-documents/*/dispatch-task").hasAnyRole(ADMIN, CLERK)
                        .requestMatchers(HttpMethod.PUT, "/api/incoming-documents/*").hasAnyRole(ADMIN, CLERK)
                        .requestMatchers(HttpMethod.DELETE, "/api/incoming-documents/*").hasAnyRole(ADMIN, CLERK)

                        // Văn bản nội bộ: đăng ký, sửa, xóa, ban hành, lưu trữ
                        .requestMatchers(HttpMethod.POST,
                                "/api/internal-documents",
                                "/api/internal-documents/*/attachment",
                                "/api/internal-documents/*/issue",
                                "/api/internal-documents/*/archive").hasAnyRole(ADMIN, CLERK)
                        .requestMatchers(HttpMethod.PUT, "/api/internal-documents/*").hasAnyRole(ADMIN, CLERK)
                        .requestMatchers(HttpMethod.DELETE, "/api/internal-documents/*").hasAnyRole(ADMIN, CLERK)

                        // Văn bản đi: phát hành, lưu trữ, xóa (soạn thảo vẫn mở cho người đã đăng nhập)
                        .requestMatchers(HttpMethod.POST,
                                "/api/outgoing-documents/*/issue",
                                "/api/outgoing-documents/*/archive").hasAnyRole(ADMIN, CLERK)
                        .requestMatchers(HttpMethod.PUT, "/api/outgoing-documents/*/recipients/*")
                                .hasAnyRole(ADMIN, CLERK)
                        .requestMatchers(HttpMethod.DELETE, "/api/outgoing-documents/*").hasAnyRole(ADMIN, CLERK)
                        .anyRequest().authenticated())
                // chưa đăng nhập thì trả 401
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                // đăng xuất
                .logout(logout -> logout
                        .logoutUrl("/api/auth/logout")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .logoutSuccessHandler((req, res, auth) -> res.setStatus(HttpServletResponse.SC_OK)));
        return http.build();
    }

    @Value("${app.cors.allowed-origins:http://localhost:4200}")
    private List<String> allowedOrigins;

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
