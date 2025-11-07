package com.ets2companion.dialogue;

import com.ets2companion.events.GameEvent;
import com.ets2companion.telemetry.models.TelemetryData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * High-level service for dialogue generation with error handling and fallback.
 * Manages DialogueGenerator, conversation history, and retry logic.
 */
public class DialogueService {
    private static final Logger logger = LoggerFactory.getLogger(DialogueService.class);
    
    private static final int RETRY_INTERVAL_SECONDS = 30;
    
    private final DialogueGenerator generator;
    private final Map<String, ConversationHistory> conversationHistories;
    private final ScheduledExecutorService retryScheduler;
    
    private boolean ollamaAvailable;
    private long lastAvailabilityCheck;
    
    /**
     * Create a new DialogueService.
     * 
     * @param baseUrl Ollama base URL
     * @param model Ollama model name
     */
    public DialogueService(String baseUrl, String model) {
        this.generator = new DialogueGenerator(baseUrl, model);
        this.conversationHistories = new HashMap<>();
        this.retryScheduler = Executors.newSingleThreadScheduledExecutor();
        this.ollamaAvailable = false;
        this.lastAvailabilityCheck = 0;
        
        // Check initial availability
        checkAvailability();
        
        // Schedule periodic availability checks if Ollama is unavailable
        if (!ollamaAvailable) {
            scheduleRetryChecks();
        }
    }
    
    /**
     * Generate dialogue for a character based on an event.
     * 
     * @param characterName Name of the character
     * @param personality Personality description
     * @param event Game event that triggered dialogue
     * @param telemetry Current telemetry data
     * @return Generated dialogue text
     */
    public String generateDialogue(String characterName, String personality, 
                                   GameEvent event, TelemetryData telemetry) {
        
        // Check if Ollama is available (with rate limiting)
        long now = System.currentTimeMillis();
        if (now - lastAvailabilityCheck > 5000) {  // Check at most every 5 seconds
            checkAvailability();
        }
        
        // If Ollama is unavailable, use fallback
        if (!ollamaAvailable) {
            logger.debug("Ollama unavailable, using fallback response for {}", characterName);
            return FallbackResponses.getFallbackResponse(characterName, event.getType());
        }
        
        try {
            // Get or create conversation history for this character
            ConversationHistory history = conversationHistories.computeIfAbsent(
                characterName, 
                k -> new ConversationHistory(characterName)
            );
            
            // Build prompts
            String systemPrompt = PromptBuilder.buildSystemPrompt(characterName, personality);
            String userPrompt = PromptBuilder.buildUserPrompt(event, telemetry);
            
            // Generate dialogue
            String response = generator.generate(systemPrompt, userPrompt, history.getHistory());
            
            // Add to conversation history
            history.addExchange(userPrompt, response);
            
            logger.info("Generated dialogue for {}: {}", characterName, response);
            return response;
            
        } catch (DialogueGenerationException e) {
            logger.error("Failed to generate dialogue for {}: {}", characterName, e.getMessage());
            
            // Mark Ollama as unavailable and schedule retry checks
            ollamaAvailable = false;
            scheduleRetryChecks();
            
            // Use fallback response
            return FallbackResponses.getFallbackResponse(characterName, event.getType());
        }
    }
    
    /**
     * Check if Ollama is available.
     */
    private void checkAvailability() {
        ollamaAvailable = generator.isAvailable();
        lastAvailabilityCheck = System.currentTimeMillis();
        
        if (ollamaAvailable) {
            logger.info("Ollama is available");
        } else {
            logger.warn("Ollama is not available at {}", generator.getBaseUrl());
        }
    }
    
    /**
     * Schedule periodic availability checks.
     */
    private void scheduleRetryChecks() {
        retryScheduler.scheduleAtFixedRate(() -> {
            try {
                checkAvailability();
                
                // If Ollama becomes available, we can stop the retry checks
                // (they'll restart automatically if it becomes unavailable again)
                if (ollamaAvailable) {
                    logger.info("Ollama connection restored");
                }
            } catch (Exception e) {
                logger.error("Error during availability check", e);
            }
        }, RETRY_INTERVAL_SECONDS, RETRY_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }
    
    /**
     * Clear conversation history for a specific character.
     * 
     * @param characterName Name of the character
     */
    public void clearHistory(String characterName) {
        ConversationHistory history = conversationHistories.get(characterName);
        if (history != null) {
            history.clear();
            logger.debug("Cleared conversation history for {}", characterName);
        }
    }
    
    /**
     * Clear all conversation histories.
     */
    public void clearAllHistories() {
        conversationHistories.values().forEach(ConversationHistory::clear);
        logger.debug("Cleared all conversation histories");
    }
    
    /**
     * Get conversation history for a character.
     * 
     * @param characterName Name of the character
     * @return Conversation history, or null if none exists
     */
    public ConversationHistory getHistory(String characterName) {
        return conversationHistories.get(characterName);
    }
    
    /**
     * Check if Ollama is currently available.
     * 
     * @return true if available, false otherwise
     */
    public boolean isOllamaAvailable() {
        return ollamaAvailable;
    }
    
    /**
     * Shutdown the service and release resources.
     */
    public void shutdown() {
        retryScheduler.shutdown();
        try {
            if (!retryScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                retryScheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            retryScheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        
        generator.close();
        logger.info("DialogueService shutdown complete");
    }
}
