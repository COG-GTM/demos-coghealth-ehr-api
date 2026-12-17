package com.medchart.ehr.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * Sign-in is handled by the OIDC provider; this endpoint returns the identity
 * from the validated access token.
 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> currentUser(JwtAuthenticationToken authentication) {
        Map<String, Object> response = new HashMap<>();
        response.put("subject", authentication.getToken().getSubject());
        response.put("username", authentication.getToken().getClaimAsString("preferred_username"));
        response.put("email", authentication.getToken().getClaimAsString("email"));
        response.put("issuer", String.valueOf(authentication.getToken().getIssuer()));
        return ResponseEntity.ok(response);
    }
}
