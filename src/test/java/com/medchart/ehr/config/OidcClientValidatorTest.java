package com.medchart.ehr.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OidcClientValidatorTest {

    private static Jwt.Builder token() {
        return Jwt.withTokenValue("t").header("alg", "RS256").subject("oidc-subject-1");
    }

    @Test
    void acceptsTokenWithClientInAudience() {
        assertThat(SecurityConfig.issuedFor("coghealth-web")
            .validate(token().audience(List.of("coghealth-web")).build()).hasErrors()).isFalse();
    }

    @Test
    void acceptsKeycloakAccessTokenWithClientAsAuthorizedParty() {
        assertThat(SecurityConfig.issuedFor("coghealth-web")
            .validate(token().audience(List.of("account")).claim("azp", "coghealth-web").build()).hasErrors()).isFalse();
    }

    @Test
    void rejectsTokenIssuedForAnotherClient() {
        assertThat(SecurityConfig.issuedFor("coghealth-web")
            .validate(token().audience(List.of("other-app")).claim("azp", "other-app").build()).hasErrors()).isTrue();
    }

    @Test
    void acceptsAccessToken() {
        assertThat(SecurityConfig.accessTokenOnly()
            .validate(token().claim("typ", "Bearer").claim("azp", "coghealth-web").build()).hasErrors()).isFalse();
    }

    @Test
    void rejectsIdTokens() {
        assertThat(SecurityConfig.accessTokenOnly()
            .validate(token().claim("typ", "ID").build()).hasErrors()).isTrue();
        assertThat(SecurityConfig.accessTokenOnly()
            .validate(token().audience(List.of("coghealth-web")).claim("at_hash", "abc").build()).hasErrors()).isTrue();
    }
}
