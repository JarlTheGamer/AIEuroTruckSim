package com.ets2companion.tts;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * HTTP client for Kokoro TTS API.
 * Converts text to speech using the OpenAI-compatible API.
 */
public class TTSEngine {
    
    private static final Logger logger = LoggerFactory.getLogger(TTSEngine.class);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);
    
    private final String baseUrl;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final Path tempDirectory;
    
    /**
     * Create a new TTSEngine instance.
     * 
     * @param baseUrl Base URL of the Kokoro TTS API (e.g., "http://localhost:8880/v1")
     * @param tempDirectory Directory for storing temporary audio files
     */
    public TTSEngine(String baseUrl, Path tempDirectory) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.objectMapper = new ObjectMapper();
        this.tempDirectory = tempDirectory;
        
        // Ensure temp directory exists
        try {
            Files.createDirectories(tempDirectory);
        } catch (IOException e) {
            logger.error("Failed to create temp directory: {}", tempDirectory, e);
        }
    }
    
    /**
     * Synthesize speech from text.
     * 
     * @param text Text to convert to speech
     * @param voiceProfile Voice profile to use (e.g., "af_sky", "af_bella")
     * @return Path to the generated audio file
     * @throws TTSException if synthesis fails
     */
    public Path synthesize(String text, String voiceProfile) throws TTSException {
        logger.debug("Synthesizing speech: text='{}', voice='{}'", text, voiceProfile);
        
        try {
            // Build request body
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", "kokoro");
            requestBody.put("input", text);
            requestBody.put("voice", voiceProfile);
            requestBody.put("response_format", "mp3");
            
            String jsonBody = objectMapper.writeValueAsString(requestBody);
            
            // Build HTTP request
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/audio/speech"))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();
            
            // Send request
            HttpResponse<InputStream> response = httpClient.send(request, 
                    HttpResponse.BodyHandlers.ofInputStream());
            
            // Check response status
            if (response.statusCode() != 200) {
                String errorBody = new String(response.body().readAllBytes());
                throw new TTSException("TTS API returned status " + response.statusCode() + ": " + errorBody);
            }
            
            // Save audio to temp file
            Path audioFile = tempDirectory.resolve(UUID.randomUUID().toString() + ".mp3");
            try (InputStream inputStream = response.body()) {
                Files.copy(inputStream, audioFile);
            }
            
            logger.info("Speech synthesized successfully: {}", audioFile);
            return audioFile;
            
        } catch (IOException e) {
            throw new TTSException("Failed to synthesize speech: I/O error", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TTSException("Speech synthesis interrupted", e);
        }
    }
    
    /**
     * Check if the Kokoro TTS service is available.
     * 
     * @return true if the service is reachable, false otherwise
     */
    public boolean isAvailable() {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/models"))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();
            
            HttpResponse<String> response = httpClient.send(request, 
                    HttpResponse.BodyHandlers.ofString());
            
            return response.statusCode() == 200;
            
        } catch (Exception e) {
            logger.debug("Kokoro TTS service not available: {}", e.getMessage());
            return false;
        }
    }
    
    /**
     * Get the temp directory used for audio files.
     * 
     * @return Path to temp directory
     */
    public Path getTempDirectory() {
        return tempDirectory;
    }
}
