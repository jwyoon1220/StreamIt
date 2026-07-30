package io.github.jwyoon1220.streamit.web.config

import io.github.jwyoon1220.streamit.web.security.JwtAuthFilter
import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter

@Configuration
@EnableWebSecurity
class SecurityConfig(private val jwtAuthFilter: JwtAuthFilter) {

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        return http
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .headers { headers ->
                // HSTS: 1 year, includeSubDomains, preload
                headers.httpStrictTransportSecurity { hsts ->
                    hsts.includeSubDomains(true)
                    hsts.preload(true)
                    hsts.maxAgeInSeconds(31536000)
                }
                headers.frameOptions { it.deny() }
                headers.contentTypeOptions { }
                headers.referrerPolicy { it.policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN) }
                headers.contentSecurityPolicy { csp ->
                    csp.policyDirectives(
                        "default-src 'self'; " +
                        "script-src 'self'; " +
                        "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; " +
                        "font-src 'self' https://fonts.gstatic.com; " +
                        "img-src 'self' data: https://i.scdn.co; " +
                        "connect-src 'self' wss:; " +
                        "frame-ancestors 'none';"
                    )
                }
            }
            .authorizeHttpRequests { auth ->
                auth
                    // Static & public pages
                    .requestMatchers(HttpMethod.GET,
                        "/", "/index.html", "/favicon.ico", "/css/**", "/js/**", "/assets/**",
                        "/login", "/signup", "/admin-login", "/admin-dashboard", "/admin-invitations",
                        "/terms", "/privacy", "/open-license", "/license", "/security"
                    ).permitAll()
                    // My page (authenticated, handled by filter redirect)
                    .requestMatchers(HttpMethod.GET, "/my").permitAll()
                    // Public songbook pages
                    .requestMatchers(HttpMethod.GET, "/songbook/**").permitAll()
                    // Auth APIs
                    .requestMatchers(HttpMethod.POST, "/api/v1/auth/**").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/admin/register").permitAll()
                    // Public songbook APIs
                    .requestMatchers(HttpMethod.GET, "/api/v1/songbook/*/allowed-songs").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/songbook/*/queue").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/songbook/*/session").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/songbook/*/request").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/songbook/search/**").permitAll()
                    // WebSocket handshake
                    .requestMatchers("/ws/**").permitAll()
                    // Public form pages
                    .requestMatchers(HttpMethod.GET, "/form", "/form/create", "/form/manage").permitAll()
                    // Public: read form definition + submit (rate-limited in controller)
                    .requestMatchers(HttpMethod.GET, "/api/v1/forms/*").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/forms/*/submit").permitAll()
                    // Admin APIs
                    .requestMatchers(HttpMethod.POST, "/api/v1/admin/invitations")
                        .hasAuthority("ROLE_SUPER_ADMIN")
                    .requestMatchers(HttpMethod.GET, "/api/v1/admin/users/pending")
                        .hasAnyAuthority("ROLE_ADMIN", "ROLE_SUPER_ADMIN")
                    .requestMatchers(HttpMethod.PATCH, "/api/v1/admin/users/*/approve")
                        .hasAuthority("ROLE_SUPER_ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/v1/admin/breach-notification")
                        .hasAuthority("ROLE_SUPER_ADMIN")
                    // Streamer-only songbook management APIs
                    .requestMatchers(HttpMethod.POST, "/api/v1/songbook/session/**")
                        .hasAuthority("ROLE_STREAMER")
                    .requestMatchers(HttpMethod.POST, "/api/v1/songbook/allowed-songs")
                        .hasAuthority("ROLE_STREAMER")
                    .requestMatchers(HttpMethod.DELETE, "/api/v1/songbook/allowed-songs/**")
                        .hasAuthority("ROLE_STREAMER")
                    .requestMatchers(HttpMethod.PATCH, "/api/v1/songbook/queue/songs/**")
                        .hasAuthority("ROLE_STREAMER")
                    .requestMatchers(HttpMethod.DELETE, "/api/v1/songbook/queue/songs/**")
                        .hasAuthority("ROLE_STREAMER")
                    // Everything else requires authentication
                    .anyRequest().authenticated()
            }
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter::class.java)
            .exceptionHandling {
                it.authenticationEntryPoint { _, response, _ ->
                    response.contentType = "application/json"
                    response.status = HttpServletResponse.SC_UNAUTHORIZED
                    response.writer.write(
                        """{"success":false,"error":{"code":"UNAUTHORIZED","message":"Authentication required"}}"""
                    )
                }
                it.accessDeniedHandler { _, response, _ ->
                    response.contentType = "application/json"
                    response.status = HttpServletResponse.SC_FORBIDDEN
                    response.writer.write(
                        """{"success":false,"error":{"code":"FORBIDDEN","message":"Access denied"}}"""
                    )
                }
            }
            .build()
    }
}
