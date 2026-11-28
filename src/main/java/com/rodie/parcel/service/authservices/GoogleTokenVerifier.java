package com.rodie.parcel.service.authservices;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Arrays;

@Service
@RequiredArgsConstructor
@Slf4j
public class GoogleTokenVerifier {

    private static final String GOOGLE_TOKEN_INFO_URL = "https://oauth2.googleapis.com/tokeninfo";
    private static final String GOOGLE_USER_INFO_URL = "https://www.googleapis.com/oauth2/v3/userinfo";

    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${google.oauth.client-id:}")
    private String configuredClientIds;

    public GoogleUserInfo verify(String idToken, String accessToken) {
        if (idToken != null && !idToken.isBlank()) {
            return verifyIdToken(idToken.trim());
        }
        if (accessToken != null && !accessToken.isBlank()) {
            return verifyAccessToken(accessToken.trim());
        }
        throw new IllegalArgumentException("Google idToken or accessToken is required");
    }

    private GoogleUserInfo verifyIdToken(String idToken) {
        String url = UriComponentsBuilder.fromHttpUrl(GOOGLE_TOKEN_INFO_URL)
                .queryParam("id_token", idToken)
                .toUriString();

        JsonNode payload = fetchJson(url, null, "Invalid or expired Google ID token");
        validateAudience(payload);

        String email = textOrNull(payload, "email");
        boolean emailVerified = isTruthy(payload.get("email_verified"));
        if (email == null || !emailVerified) {
            throw new IllegalArgumentException("Google account email is missing or not verified");
        }

        String sub = textOrNull(payload, "sub");
        String name = textOrNull(payload, "name");
        String picture = textOrNull(payload, "picture");

        return GoogleUserInfo.builder()
                .sub(sub)
                .email(email.trim().toLowerCase())
                .name(name != null ? name.trim() : email.split("@")[0])
                .picture(picture)
                .emailVerified(true)
                .build();
    }

    private GoogleUserInfo verifyAccessToken(String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);

        JsonNode payload = fetchJson(GOOGLE_USER_INFO_URL, headers, "Invalid or expired Google access token");

        String email = textOrNull(payload, "email");
        boolean emailVerified = isTruthy(payload.get("email_verified"));
        if (email == null || !emailVerified) {
            throw new IllegalArgumentException("Google account email is missing or not verified");
        }

        String sub = textOrNull(payload, "sub");
        String name = textOrNull(payload, "name");
        String picture = textOrNull(payload, "picture");

        return GoogleUserInfo.builder()
                .sub(sub)
                .email(email.trim().toLowerCase())
                .name(name != null ? name.trim() : email.split("@")[0])
                .picture(picture)
                .emailVerified(true)
                .build();
    }

    private JsonNode fetchJson(String url, HttpHeaders headers, String errorMessage) {
        try {
            HttpEntity<Void> entity = headers != null ? new HttpEntity<>(headers) : new HttpEntity<>(new HttpHeaders());
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.GET, entity, String.class);
            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalArgumentException(errorMessage);
            }
            return objectMapper.readTree(response.getBody());
        } catch (RestClientException ex) {
            log.warn("Google token verification failed: {}", ex.getMessage());
            throw new IllegalArgumentException(errorMessage);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Failed to parse Google user payload: {}", ex.getMessage());
            throw new IllegalArgumentException(errorMessage);
        }
    }

    private void validateAudience(JsonNode payload) {
        if (configuredClientIds == null || configuredClientIds.isBlank()) {
            return;
        }
        String aud = textOrNull(payload, "aud");
        String azp = textOrNull(payload, "azp");
        boolean matches = Arrays.stream(configuredClientIds.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .anyMatch(id -> id.equals(aud) || id.equals(azp));
        if (!matches) {
            throw new IllegalArgumentException("Google token audience does not match configured client ID");
        }
    }

    private String textOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asText();
        return (text != null && !text.isBlank()) ? text : null;
    }

    private boolean isTruthy(JsonNode node) {
        if (node == null || node.isNull()) {
            return false;
        }
        if (node.isBoolean()) {
            return node.asBoolean();
        }
        return "true".equalsIgnoreCase(node.asText());
    }

    @Getter
    @Builder
    @AllArgsConstructor
    public static class GoogleUserInfo {
        private final String sub;
        private final String email;
        private final String name;
        private final String picture;
        private final boolean emailVerified;
    }
}
