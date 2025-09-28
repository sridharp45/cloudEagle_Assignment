
package com.dropBox.test.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class DropBoxService {

    @Value("${dropbox.client.id}")
    private String clientId;

    @Value("${dropbox.client.secret}")
    private String clientSecret;

    @Value("${dropbox.redirect.uri}")
    private String redirectUri;

    @Value("${dropbox.auth.url}")
    private String authUrl;

    @Value("${dropbox.token.url}")
    private String tokenUrl;

    @Value("${dropbox.api.url}")
    private String apiUrl;

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    public DropBoxService() {
        this.webClient = WebClient.builder().build();
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Generate authorization URL manually (equivalent to Node.js authorize function)
     */
    public String generateAuthorizationUrl() {
        try {
            String state = UUID.randomUUID().toString();

            // Construct authorization URL manually
            StringBuilder authUrlBuilder = new StringBuilder(authUrl);
            authUrlBuilder.append("?client_id=").append(URLEncoder.encode(clientId, StandardCharsets.UTF_8));
            authUrlBuilder.append("&redirect_uri=").append(URLEncoder.encode(redirectUri, StandardCharsets.UTF_8));
            authUrlBuilder.append("&response_type=code");
            authUrlBuilder.append("&state=").append(state);
            authUrlBuilder.append("&token_access_type=offline"); // For refresh tokens

            return authUrlBuilder.toString();

        } catch (Exception e) {
            throw new RuntimeException("Failed to generate authorization URL", e);
        }
    }

    /**
     * Exchange authorization code for access token using manual HTTP calls
     */
    public Map<String, Object> exchangeCodeForToken(String code) {
        try {
            // Prepare form data for token exchange
            MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
            formData.add("code", code);
            formData.add("grant_type", "authorization_code");
            formData.add("client_id", clientId);
            formData.add("client_secret", clientSecret);
            formData.add("redirect_uri", redirectUri);

            // Make POST request to token endpoint
            String response = webClient.post()
                    .uri(tokenUrl)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_FORM_URLENCODED_VALUE)
                    .body(BodyInserters.fromFormData(formData))
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            // Parse JSON response
            JsonNode jsonNode = objectMapper.readTree(response);

            Map<String, Object> tokenData = new HashMap<>();
            tokenData.put("access_token", jsonNode.get("access_token").asText());
            tokenData.put("token_type", jsonNode.get("token_type").asText());
            tokenData.put("account_id", jsonNode.get("account_id").asText());
            tokenData.put("uid", jsonNode.get("uid").asText());

            // Handle refresh token if present (offline access)
            if (jsonNode.has("refresh_token")) {
                tokenData.put("refresh_token", jsonNode.get("refresh_token").asText());
            }

            if (jsonNode.has("expires_in")) {
                tokenData.put("expires_in", jsonNode.get("expires_in").asInt());
            }

            return tokenData;

        } catch (Exception e) {
            throw new RuntimeException("Failed to exchange code for token", e);
        }
    }

    /**
     * Get user account info using manual API call
     */
    public Map<String, Object> getUserAccountInfo(String accessToken) {
        try {
            String response = webClient.post()
                    .uri(apiUrl + "/users/get_current_account")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            JsonNode jsonNode = objectMapper.readTree(response);

            Map<String, Object> userInfo = new HashMap<>();
            userInfo.put("account_id", jsonNode.get("account_id").asText());
            userInfo.put("email", jsonNode.get("email").asText());

            // Parse name object
            JsonNode nameNode = jsonNode.get("name");
            userInfo.put("display_name", nameNode.get("display_name").asText());
            userInfo.put("given_name", nameNode.get("given_name").asText());
            userInfo.put("surname", nameNode.get("surname").asText());

            // Profile photo URL if available
            if (jsonNode.has("profile_photo_url")) {
                userInfo.put("profile_photo_url", jsonNode.get("profile_photo_url").asText());
            }

            return userInfo;

        } catch (Exception e) {
            throw new RuntimeException("Failed to get user account info", e);
        }
    }

    /**
     * List files in root folder using manual API call
     */
    public Map<String, Object> listFiles(String accessToken) {
        try {
            // Request body for list_folder
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("path", "");
            requestBody.put("recursive", false);
            requestBody.put("include_media_info", false);
            requestBody.put("include_deleted", false);
            requestBody.put("include_has_explicit_shared_members", false);

            String response = webClient.post()
                    .uri(apiUrl + "/files/list_folder")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .body(BodyInserters.fromValue(requestBody))
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            JsonNode jsonNode = objectMapper.readTree(response);

            Map<String, Object> result = new HashMap<>();
            result.put("entries", jsonNode.get("entries"));
            result.put("cursor", jsonNode.get("cursor").asText());
            result.put("has_more", jsonNode.get("has_more").asBoolean());

            return result;

        } catch (Exception e) {
            throw new RuntimeException("Failed to list files", e);
        }
    }

    /**
     * Refresh access token using refresh token
     */
    public Map<String, Object> refreshAccessToken(String refreshToken) {
        try {
            MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
            formData.add("grant_type", "refresh_token");
            formData.add("refresh_token", refreshToken);
            formData.add("client_id", clientId);
            formData.add("client_secret", clientSecret);

            String response = webClient.post()
                    .uri(tokenUrl)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_FORM_URLENCODED_VALUE)
                    .body(BodyInserters.fromFormData(formData))
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            JsonNode jsonNode = objectMapper.readTree(response);

            Map<String, Object> tokenData = new HashMap<>();
            tokenData.put("access_token", jsonNode.get("access_token").asText());
            tokenData.put("token_type", jsonNode.get("token_type").asText());
            tokenData.put("expires_in", jsonNode.get("expires_in").asInt());

            return tokenData;

        } catch (Exception e) {
            throw new RuntimeException("Failed to refresh access token", e);
        }
    }
}
