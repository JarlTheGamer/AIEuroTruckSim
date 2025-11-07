package com.ets2companion.dialogue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.util.Timeout;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * HTTP client for generating dialogue using Ollama API.
 * Sends prompts to a local Ollama instance and receives generated text responses.
 */
public class DialogueGenerator {
    private static final Logger logger = LoggerFactory.getLogger(DialogueGenerator.class);
    
    private static final int TIMEOUT_SECONDS = 5;
    private static final int MAX_TOKENS = 50;
    
    private final String baseUrl;
    private final String model;
    private final CloseableHttpClient httpClient;
    private final ObjectMapper objectMapper;
    
    /**
     * Create a new DialogueGenerator.
     * 
     * @param baseUrl Base URL of the Ollama API (e.g., "http://localhost:11434")
     * @param model Model name to use (e.g., "llama3.1:3b")
     */
    public DialogueGenerator(String baseUrl, String model) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.model = model;
        this.httpClient = HttpClients.createDefault();
        this.objectMapper = new ObjectMapper();
        
        logger.info("DialogueGenerator initialized with model={} at {}", model, baseUrl);
    }
    
    /**
     * Generate dialogue based on a prompt and character context.
     * 
     * @param systemPrompt System prompt defining character personality
     * @param userPrompt User prompt with event context
     * @param conversationHistory Optional conversation history (last 5 exchanges)
     * @return Generated dialogue text
     * @throws DialogueGenerationException if generation fails
     */
    public String generate(String systemPrompt, String userPrompt, List<String> conversationHistory) 
            throws DialogueGenerationException {
        
        if (systemPrompt == null || systemPrompt.isEmpty()) {
            throw new IllegalArgumentException("System prompt cannot be null or empty");
        }
        if (userPrompt == null || userPrompt.isEmpty()) {
            throw new IllegalArgumentException("User prompt cannot be null or empty");
        }
        
        try {
            // Build the request payload
            Map<String, Object> requestBody = buildRequestBody(systemPrompt, userPrompt, conversationHistory);
            String jsonRequest = objectMapper.writeValueAsString(requestBody);
            
            logger.debug("Sending request to Ollama: model={}, prompt_length={}", 
                    model, userPrompt.length());
            
            // Create HTTP POST request
            HttpPost httpPost = new HttpPost(baseUrl + "/api/generate");
            httpPost.setEntity(new StringEntity(jsonRequest, ContentType.APPLICATION_JSON));
            httpPost.setConfig(org.apache.hc.client5.http.config.RequestConfig.custom()
                    .setResponseTimeout(Timeout.ofSeconds(TIMEOUT_SECONDS))
                    .build());
            
            // Execute request
            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                int statusCode = response.getCode();
                
                if (statusCode != 200) {
                    String errorMsg = String.format("Ollama API returned status %d", statusCode);
                    logger.error(errorMsg);
                    throw new DialogueGenerationException(errorMsg);
                }
                
                // Parse response
                String responseBody = new String(
                        response.getEntity().getContent().readAllBytes(), 
                        StandardCharsets.UTF_8);
                
                String generatedText = parseResponse(responseBody);
                logger.debug("Generated dialogue: {}", generatedText);
                
                return generatedText;
            }
            
        } catch (IOException e) {
            String errorMsg = "Failed to communicate with Ollama API: " + e.getMessage();
            logger.error(errorMsg, e);
            throw new DialogueGenerationException(errorMsg, e);
        }
    }
    
    /**
     * Build the request body for Ollama API.
     */
    private Map<String, Object> buildRequestBody(String systemPrompt, String userPrompt, 
                                                   List<String> conversationHistory) {
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", model);
        requestBody.put("stream", false);
        
        // Build the full prompt with system, history, and user prompt
        StringBuilder fullPrompt = new StringBuilder();
        fullPrompt.append("System: ").append(systemPrompt).append("\n\n");
        
        // Add conversation history if provided
        if (conversationHistory != null && !conversationHistory.isEmpty()) {
            fullPrompt.append("Previous conversation:\n");
            for (String exchange : conversationHistory) {
                fullPrompt.append(exchange).append("\n");
            }
            fullPrompt.append("\n");
        }
        
        fullPrompt.append("User: ").append(userPrompt).append("\n");
        fullPrompt.append("Assistant:");
        
        requestBody.put("prompt", fullPrompt.toString());
        
        // Set options for short, concise responses
        Map<String, Object> options = new HashMap<>();
        options.put("num_predict", MAX_TOKENS);
        options.put("temperature", 0.7);
        options.put("top_p", 0.9);
        requestBody.put("options", options);
        
        return requestBody;
    }
    
    /**
     * Parse the response from Ollama API.
     * Ollama returns JSON with a "response" field containing the generated text.
     */
    private String parseResponse(String responseBody) throws DialogueGenerationException {
        try {
            JsonNode rootNode = objectMapper.readTree(responseBody);
            
            if (!rootNode.has("response")) {
                throw new DialogueGenerationException("Invalid response format: missing 'response' field");
            }
            
            String generatedText = rootNode.get("response").asText().trim();
            
            if (generatedText.isEmpty()) {
                throw new DialogueGenerationException("Generated text is empty");
            }
            
            return generatedText;
            
        } catch (IOException e) {
            String errorMsg = "Failed to parse Ollama response: " + e.getMessage();
            logger.error(errorMsg, e);
            throw new DialogueGenerationException(errorMsg, e);
        }
    }
    
    /**
     * Check if Ollama is available and responding.
     * 
     * @return true if Ollama is available, false otherwise
     */
    public boolean isAvailable() {
        try {
            // Try to get the list of models as a health check
            HttpPost httpPost = new HttpPost(baseUrl + "/api/tags");
            httpPost.setConfig(org.apache.hc.client5.http.config.RequestConfig.custom()
                    .setResponseTimeout(Timeout.ofSeconds(2))
                    .build());
            
            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                boolean available = response.getCode() == 200;
                logger.debug("Ollama availability check: {}", available);
                return available;
            }
            
        } catch (IOException e) {
            logger.debug("Ollama is not available: {}", e.getMessage());
            return false;
        }
    }
    
    /**
     * Close the HTTP client and release resources.
     */
    public void close() {
        try {
            httpClient.close();
            logger.info("DialogueGenerator closed");
        } catch (IOException e) {
            logger.error("Error closing HTTP client", e);
        }
    }
    
    /**
     * Get the configured model name.
     */
    public String getModel() {
        return model;
    }
    
    /**
     * Get the configured base URL.
     */
    public String getBaseUrl() {
        return baseUrl;
    }
}
