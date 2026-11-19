package com.crosskey.propertymanager.modules.auth.oauth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.crosskey.propertymanager.shared.exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Collections;

@Slf4j
@Service
public class GoogleOAuthService {

    @Value("${app.google.client-id}")
    private String clientId;

    @Value("${app.google.client-secret}")
    private String clientSecret;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";

    private GoogleIdTokenVerifier verifier;

    @PostConstruct
    void init() {
        this.verifier = new GoogleIdTokenVerifier.Builder(
                new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(Collections.singletonList(clientId))
                .build();
    }

    /**
     * Exchange the frontend's authorization code for Google tokens,
     * then verify the id_token and return the user's identity.
     */
    public GoogleUserInfo exchangeCodeForUser(String code, String redirectUri) {
        // 1. POST to Google token endpoint
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("code", code);
        params.add("client_id", clientId);
        params.add("client_secret", clientSecret);
        params.add("redirect_uri", redirectUri);
        params.add("grant_type", "authorization_code");

        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(params, headers);
        ResponseEntity<String> response;
        try {
            response = restTemplate.exchange(
                    TOKEN_ENDPOINT, HttpMethod.POST, request, String.class);
        } catch (Exception e) {
            log.error("Google token exchange failed: {}", e.getMessage());
            throw new BadRequestException("Google authentication failed — invalid code");
        }

        if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            throw new BadRequestException("Google authentication failed");
        }

        // 2. Parse id_token
        JsonNode body;
        try {
            body = objectMapper.readTree(response.getBody());
        } catch (IOException e) {
            throw new BadRequestException("Google response could not be parsed");
        }

        String idTokenString = body.path("id_token").asText(null);
        if (idTokenString == null || idTokenString.isBlank()) {
            throw new BadRequestException("Google did not return an id_token");
        }

        // 3. Verify signature against Google's public keys
        GoogleIdToken idToken;
        try {
            idToken = verifier.verify(idTokenString);
        } catch (GeneralSecurityException | IOException e) {
            throw new BadRequestException("Google id_token could not be verified");
        }

        if (idToken == null) {
            throw new BadRequestException("Google id_token is invalid or tampered");
        }

        GoogleIdToken.Payload payload = idToken.getPayload();

        boolean emailVerified = Boolean.TRUE.equals(payload.getEmailVerified());
        if (!emailVerified) {
            throw new BadRequestException("Google account email is not verified");
        }

        return GoogleUserInfo.builder()
                .sub(payload.getSubject())
                .email(payload.getEmail())
                .emailVerified(true)
                .name((String) payload.get("name"))
                .pictureUrl((String) payload.get("picture"))
                .build();
    }
}