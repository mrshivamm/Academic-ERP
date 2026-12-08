package edu.erp.admission.config;

import edu.erp.admission.service.CustomOAuth2UserService;
import edu.erp.admission.service.CustomOidcUserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;

import org.springframework.util.StringUtils;
import org.springframework.web.cors.*;

import java.util.List;
import java.util.function.Supplier;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(
            HttpSecurity http,
            CustomOAuth2UserService oauth,
            CustomOidcUserService oidc,
            @Value("${app.frontend-url}") String frontendUrl
    ) throws Exception {

        http
            .cors(Customizer.withDefaults())

            .csrf(csrf -> csrf
                .csrfTokenRepository(
                    CookieCsrfTokenRepository.withHttpOnlyFalse()
                )
                .csrfTokenRequestHandler(
                    new SpaCsrfTokenRequestHandler()
                )
            )

            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/",
                    "/error",
                    "/oauth2/**",
                    "/login/**"
                ).permitAll()

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/health",
                    "/api/auth/csrf"
                ).permitAll()

                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/select-role"
                ).permitAll()

                .anyRequest().authenticated()
            )

            .oauth2Login(oauth2 -> oauth2
                .userInfoEndpoint(userInfo -> userInfo
                    .userService(oauth)
                    .oidcUserService(oidc)
                )
                .successHandler((request, response, authentication) -> {
                    var session = request.getSession(false);
                    String selectedRole = session == null
                            ? null
                            : (String) session.getAttribute("SELECTED_LOGIN_ROLE");

                    boolean authenticatedAsAdmin = authentication.getAuthorities()
                            .stream()
                            .anyMatch(authority ->
                                    "ROLE_ADMIN".equals(authority.getAuthority())
                            );

                    boolean roleMatches =
                            ("ADMIN".equals(selectedRole) && authenticatedAsAdmin)
                            || ("STUDENT".equals(selectedRole) && !authenticatedAsAdmin);

                    if (!roleMatches) {
                        if (session != null) {
                            session.invalidate();
                        }
                        response.sendRedirect(
                                frontendUrl + "/?error=role_mismatch"
                        );
                        return;
                    }

                    session.removeAttribute("SELECTED_LOGIN_ROLE");
                    response.sendRedirect(frontendUrl + "/dashboard");
                })
            )

            .logout(logout -> logout
                .logoutUrl("/logout")
                .invalidateHttpSession(true)
                .clearAuthentication(true)
                .deleteCookies("JSESSIONID", "XSRF-TOKEN")
                .logoutSuccessHandler((request, response, authentication) -> {
                    response.setStatus(HttpServletResponse.SC_OK);
                    response.setContentType("application/json");
                    response.setCharacterEncoding("UTF-8");
                    response.setHeader("Cache-Control", "no-store");

                    response.getWriter().write(
                        "{\"message\":\"Logged out successfully\"}"
                    );
                })
                .permitAll()
            );

        return http.build();
    }

    private static final class SpaCsrfTokenRequestHandler
            implements CsrfTokenRequestHandler {

        private final CsrfTokenRequestHandler plain =
                new CsrfTokenRequestAttributeHandler();

        private final CsrfTokenRequestHandler xor =
                new XorCsrfTokenRequestAttributeHandler();

        @Override
        public void handle(
                HttpServletRequest request,
                HttpServletResponse response,
                Supplier<CsrfToken> csrfToken
        ) {
            this.xor.handle(request, response, csrfToken);
            csrfToken.get();
        }

        @Override
        public String resolveCsrfTokenValue(
                HttpServletRequest request,
                CsrfToken csrfToken
        ) {
            String headerValue =
                    request.getHeader(csrfToken.getHeaderName());

            if (StringUtils.hasText(headerValue)) {
                return this.plain.resolveCsrfTokenValue(
                        request, csrfToken
                );
            }

            return this.xor.resolveCsrfTokenValue(
                    request, csrfToken
            );
        }
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${app.frontend-url}") String frontendUrl
    ) {
        CorsConfiguration config = new CorsConfiguration();

        config.setAllowedOrigins(List.of(frontendUrl));

        config.setAllowedMethods(List.of(
                "GET", "POST", "PUT", "DELETE", "OPTIONS"
        ));

        config.setAllowedHeaders(List.of(
                "Content-Type", "X-XSRF-TOKEN", "Accept"
        ));

        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", config);

        return source;
    }
}