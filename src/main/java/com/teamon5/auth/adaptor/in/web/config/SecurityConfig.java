package com.teamon5.auth.adaptor.in.web.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamon5.auth.adaptor.in.web.security.AccessTokenAuthenticationFilter;
import com.teamon5.auth.adaptor.in.web.security.AuthErrorWriter;
import com.teamon5.auth.application.port.out.SessionStore;
import com.teamon5.auth.application.port.out.TokenProviderPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            TokenProviderPort tokenProviderPort,
            SessionStore sessionStore,
            Clock clock,
            ObjectMapper objectMapper
    ) throws Exception {
        AccessTokenAuthenticationFilter accessTokenFilter =
                new AccessTokenAuthenticationFilter(tokenProviderPort, sessionStore, clock);
        AuthErrorWriter errors = new AuthErrorWriter(objectMapper);
        http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .anonymous(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/auth/signup",
                                "/api/v1/auth/signup/email-code",
                                "/api/v1/auth/signup/email-code/verify",
                                "/api/v1/auth/login",
                                "/api/v1/auth/refresh",
                                "/api/v1/auth/otp",
                                "/api/v1/auth/otp/verify",
                                "/api/v1/auth/find-id/email-code",
                                "/api/v1/auth/find-id",
                                "/api/v1/auth/password-reset/email-code",
                                "/api/v1/auth/password-reset/email-code/verify",
                                "/api/v1/auth/password-reset",
                                "/api/v1/auth/oauth/*").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers(
                                "/v3/api-docs",
                                "/v3/api-docs/**",
                                "/swagger-ui.html",
                                "/swagger-ui/**").permitAll()
                        .anyRequest().authenticated()
                )
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint((request, response, authException) -> {
                            Object stored = request.getAttribute(AccessTokenAuthenticationFilter.AUTH_ERROR);
                            AuthErrorCode code = stored instanceof AuthErrorCode authErrorCode
                                    ? authErrorCode
                                    : AuthErrorCode.INVALID_ACCESS_TOKEN;
                            errors.write(response, code);
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                errors.write(response, AuthErrorCode.INVALID_ACCESS_TOKEN))
                )
                .addFilterBefore(accessTokenFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public UserDetailsService userDetailsService() {
        return username -> {
            throw new UsernameNotFoundException("local user store is not used");
        };
    }
}
