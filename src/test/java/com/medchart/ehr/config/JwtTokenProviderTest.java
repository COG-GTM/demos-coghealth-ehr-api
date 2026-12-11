package com.medchart.ehr.config;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    private static JwtTokenProvider providerWithSecret(String secret) {
        JwtTokenProvider provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", secret);
        ReflectionTestUtils.setField(provider, "jwtExpirationInMs", 60_000);
        provider.initSigningKey();
        return provider;
    }

    @Test
    void tokenForgedWithDefaultSecretIsRejected() {
        JwtTokenProvider provider = providerWithSecret(JwtTokenProvider.DEFAULT_DEV_SECRET);
        String forged = Jwts.builder()
                .setSubject("admin")
                .setExpiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(JwtTokenProvider.DEFAULT_DEV_SECRET.getBytes(StandardCharsets.UTF_8)),
                        SignatureAlgorithm.HS256)
                .compact();

        assertThatThrownBy(() -> provider.getUsernameFromToken(forged)).isInstanceOf(Exception.class);
    }

    @Test
    void defaultSecretStillIssuesUsableTokens() {
        JwtTokenProvider provider = providerWithSecret(JwtTokenProvider.DEFAULT_DEV_SECRET);
        UserDetails admin = new User("admin", "unused", Collections.emptyList());

        String token = provider.generateTokenFromUsername("admin");

        assertThat(provider.validateToken(token, admin)).isTrue();
    }

    @Test
    void shortConfiguredSecretFailsFast() {
        assertThatThrownBy(() -> providerWithSecret("too-short-secret"))
                .isInstanceOf(IllegalStateException.class);
    }
}
