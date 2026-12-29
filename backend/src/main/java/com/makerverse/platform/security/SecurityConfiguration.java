package com.makerverse.platform.security;

import com.makerverse.identity.Argon2PasswordHasher;
import com.makerverse.platform.api.RequestTraceFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.beans.factory.annotation.Value;

@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class SecurityConfiguration {
    @Bean
    SameOriginPolicy sameOriginPolicy(@Value("${makerverse.security.allowed-origin:}") String allowedOrigin) {
        return new SameOriginPolicy(allowedOrigin);
    }

    @Bean
    FilterRegistrationBean<CsrfOriginFilter> csrfFilterServletRegistration(CsrfOriginFilter filter) {
        FilterRegistrationBean<CsrfOriginFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    SecurityFilterChain applicationSecurity(HttpSecurity http, RequestTraceFilter traceFilter,
                                            SecurityContextRepository securityContextRepository,
                                            CsrfOriginFilter csrfOriginFilter, ForwardRecoveryMode recoveryMode) throws Exception {
        return http
                .headers(headers -> headers
                        // TLS terminates at the trusted ingress. Browsers ignore HSTS
                        // over HTTP, so no forwarded-protocol header needs to be trusted.
                        .httpStrictTransportSecurity(hsts -> hsts
                                .requestMatcher(request -> true)
                                .includeSubDomains(false)
                                .maxAgeInSeconds(31536000))
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                                "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
                                + "img-src 'self' data: blob:; connect-src 'self'; object-src 'none'; "
                                + "base-uri 'self'; frame-ancestors 'none'; form-action 'self'"))
                        .referrerPolicy(referrer -> referrer.policy(
                                org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN)))
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/health", "/api/v1/health/live", "/api/v1/health/ready",
                                "/api/v1/auth/csrf",
                                "/", "/index.html", "/assets/**", "/favicon.svg",
                                "/landing.html", "/landing.css", "/og-makerverse.png",
                                "/paper-workspace.png", "/robots.txt", "/sitemap.xml").permitAll()
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/auth/registrations", "/api/v1/auth/registrations/resend",
                                "/api/v1/auth/registrations/verify", "/api/v1/auth/login", "/api/v1/auth/guest",
                                "/api/v1/auth/password/reset-requests", "/api/v1/auth/password/resets").permitAll()
                        .requestMatchers("/api/v1/projects/*/sharing", "/api/v1/projects/*/sharing/**",
                                "/api/v1/auth/password/change", "/api/v1/ops/**").hasAuthority("APP_USER")
                        .anyRequest().authenticated())
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, exception) -> {
                    boolean unavailable = exception instanceof AuthenticationServiceException;
                    int status = unavailable ? HttpStatus.SERVICE_UNAVAILABLE.value() : HttpStatus.UNAUTHORIZED.value();
                    String code = unavailable ? "SECURITY_CONTROL_UNAVAILABLE" : "AUTH_REQUIRED";
                    String title = unavailable ? "Security control unavailable" : "Authentication required";
                    String detail = unavailable ? "Authentication cannot be verified right now."
                            : "Authentication is required for this resource.";
                    String type = unavailable ? "https://makerverse.invalid/problems/security-control-unavailable"
                            : "https://makerverse.invalid/problems/auth-required";
                    response.setStatus(status);
                    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                    response.setCharacterEncoding("UTF-8");
                    response.setHeader("Cache-Control", "no-store");
                    Object traceId = request.getAttribute(RequestTraceFilter.TRACE_ID_ATTRIBUTE);
                    String id = traceId instanceof String value ? value : "unavailable";
                    response.getWriter().write("{\"type\":\"" + type + "\",\"title\":\"" + title
                            + "\",\"status\":" + status + ",\"detail\":\"" + detail
                            + "\",\"code\":\"" + code + "\",\"traceId\":\"" + id + "\"}");
                }))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                .addFilterBefore(traceFilter, SecurityContextHolderFilter.class)
                .addFilterAfter(csrfOriginFilter, AuthorizationFilter.class)
                .addFilterAfter(new ForwardRecoveryFilter(recoveryMode), CsrfOriginFilter.class)
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new Argon2PasswordHasher();
    }
}
