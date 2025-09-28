package com.dropBox.test.Controller;

import com.dropBox.test.service.DropBoxService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
        import org.springframework.web.servlet.view.RedirectView;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class DropBoxController {

    private static final Logger logger = LoggerFactory.getLogger(DropBoxController.class);

    @Autowired
    private DropBoxService dropboxService;

    /**
     * Initiate Dropbox OAuth authorization
     */
    @GetMapping("/authorize/dropbox")
    public RedirectView authorizeDropbox() {
        try {
            logger.info("Generating Dropbox authorization URL manually");
            String authUrl = dropboxService.generateAuthorizationUrl();
            logger.debug("Authorization URL: {}", authUrl);

            return new RedirectView(authUrl);
        } catch (Exception e) {
            logger.error("Error generating authorization URL", e);
            throw new RuntimeException("Authorization failed", e);
        }
    }

    /**
     * Handle Dropbox OAuth redirect
     */
    @GetMapping("/dropbox/redirect")
    public ResponseEntity<Map<String, Object>> handleDropboxRedirect(
            @RequestParam String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error) {

        try {
            if (error != null) {
                logger.error("OAuth error: {}", error);
                Map<String, Object> errorResponse = new HashMap<>();
                errorResponse.put("error", error);
                return ResponseEntity.badRequest().body(errorResponse);
            }

            logger.info("Handling OAuth redirect with code: {}", code);

            // Exchange code for token using manual HTTP call
            Map<String, Object> tokenData = dropboxService.exchangeCodeForToken(code);

            // Get user info using manual API call
            String accessToken = (String) tokenData.get("access_token");
            Map<String, Object> userInfo = dropboxService.getUserAccountInfo(accessToken);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("token_data", tokenData);
            response.put("user_info", userInfo);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error handling OAuth redirect", e);
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", "Failed to complete OAuth flow");
            errorResponse.put("message", e.getMessage());
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }

    /**
     * Test endpoint to list user's files
     */
    @PostMapping("/dropbox/list-files")
    public ResponseEntity<Map<String, Object>> listFiles(@RequestBody Map<String, String> request) {
        try {
            String accessToken = request.get("access_token");
            if (accessToken == null || accessToken.trim().isEmpty()) {
                Map<String, Object> errorResponse = new HashMap<>();
                errorResponse.put("error", "Access token is required");
                return ResponseEntity.badRequest().body(errorResponse);
            }

            Map<String, Object> files = dropboxService.listFiles(accessToken);
            return ResponseEntity.ok(files);

        } catch (Exception e) {
            logger.error("Error listing files", e);
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", "Failed to list files");
            errorResponse.put("message", e.getMessage());
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }

    /**
     * Refresh access token endpoint
     */
    @PostMapping("/dropbox/refresh-token")
    public ResponseEntity<Map<String, Object>> refreshToken(@RequestBody Map<String, String> request) {
        try {
            String refreshToken = request.get("refresh_token");
            if (refreshToken == null || refreshToken.trim().isEmpty()) {
                Map<String, Object> errorResponse = new HashMap<>();
                errorResponse.put("error", "Refresh token is required");
                return ResponseEntity.badRequest().body(errorResponse);
            }

            Map<String, Object> newTokenData = dropboxService.refreshAccessToken(refreshToken);
            return ResponseEntity.ok(newTokenData);

        } catch (Exception e) {
            logger.error("Error refreshing token", e);
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", "Failed to refresh token");
            errorResponse.put("message", e.getMessage());
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }

    /**
     * Get user info endpoint
     */
    @PostMapping("/dropbox/user-info")
    public ResponseEntity<Map<String, Object>> getUserInfo(@RequestBody Map<String, String> request) {
        try {
            String accessToken = request.get("access_token");
            if (accessToken == null || accessToken.trim().isEmpty()) {
                Map<String, Object> errorResponse = new HashMap<>();
                errorResponse.put("error", "Access token is required");
                return ResponseEntity.badRequest().body(errorResponse);
            }

            Map<String, Object> userInfo = dropboxService.getUserAccountInfo(accessToken);
            return ResponseEntity.ok(userInfo);

        } catch (Exception e) {
            logger.error("Error getting user info", e);
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", "Failed to get user info");
            errorResponse.put("message", e.getMessage());
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }

    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        Map<String, String> response = new HashMap<>();
        response.put("status", "OK");
        response.put("service", "Dropbox Manual OAuth Spring Boot");
        return ResponseEntity.ok(response);
    }
}
