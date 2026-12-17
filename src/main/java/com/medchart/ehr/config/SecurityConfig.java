package com.medchart.ehr.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoders;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.SupplierJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${medchart.security.oidc.issuer}")
    private String oidcIssuer;

    @Value("${medchart.security.oidc.client-id}")
    private String oidcClientId;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors().and()
            .csrf().disable()
            .sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            .and()
            .authorizeRequests()
                .mvcMatchers("/auth/me").authenticated()
                .antMatchers("/**").permitAll()
            .and()
            .oauth2ResourceServer().jwt();

        return http.build();
    }

    /**
     * Validates bearer tokens against the OIDC provider's JWKS (discovered from OIDC_ISSUER),
     * enforcing signature, expiry, issuer and that the token was issued for OIDC_CLIENT_ID
     * (in `aud`, or in `azp` as Keycloak does for access tokens). ID tokens are rejected.
     */
    @Bean
    public JwtDecoder jwtDecoder() {
        if (!StringUtils.hasText(oidcIssuer) || !StringUtils.hasText(oidcClientId)) {
            return token -> {
                throw new BadJwtException("OIDC_ISSUER and OIDC_CLIENT_ID must be configured");
            };
        }
        return new SupplierJwtDecoder(() -> {
            NimbusJwtDecoder decoder = JwtDecoders.fromIssuerLocation(oidcIssuer);
            decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(oidcIssuer),
                issuedFor(oidcClientId),
                accessTokenOnly()
            ));
            return decoder;
        });
    }

    static OAuth2TokenValidator<Jwt> issuedFor(String clientId) {
        return jwt -> (jwt.getAudience() != null && jwt.getAudience().contains(clientId))
                || clientId.equals(jwt.getClaimAsString("azp"))
            ? OAuth2TokenValidatorResult.success()
            : OAuth2TokenValidatorResult.failure(
                new OAuth2Error("invalid_token", "Token was not issued for the configured OIDC client", null));
    }

    static OAuth2TokenValidator<Jwt> accessTokenOnly() {
        return jwt -> "ID".equals(jwt.getClaimAsString("typ")) || jwt.hasClaim("at_hash")
            ? OAuth2TokenValidatorResult.failure(
                new OAuth2Error("invalid_token", "ID tokens are not accepted as API credentials", null))
            : OAuth2TokenValidatorResult.success();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of("http://localhost:5173", "http://localhost:5178", "http://localhost:3000"));
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);
        
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
