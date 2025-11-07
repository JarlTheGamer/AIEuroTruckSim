package com.ets2companion.characters;

import com.ets2companion.events.GameEvent;
import com.ets2companion.telemetry.models.TelemetryData;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

/**
 * Abstract base class for all AI characters in the system.
 * Each character has a unique personality, voice profile, and responds to specific game events.
 */
public abstract class Character {
    protected String name;
    protected String voiceProfile;
    protected String personality;
    protected boolean enabled;
    protected long lastSpoke;
    protected long cooldownMillis;
    protected LinkedList<String> conversationHistory;
    protected static final int MAX_HISTORY_SIZE = 5;
    protected long lastInteractionTime;

    /**
     * Create a new character.
     * 
     * @param name Character name
     * @param voiceProfile Kokoro TTS voice profile (e.g., "af_sky", "af_bella")
     * @param personality Character personality description for dialogue generation
     * @param enabled Whether this character is enabled
     * @param cooldownMillis Minimum time in milliseconds between responses
     */
    public Character(String name, String voiceProfile, String personality, boolean enabled, long cooldownMillis) {
        this.name = name;
        this.voiceProfile = voiceProfile;
        this.personality = personality;
        this.enabled = enabled;
        this.cooldownMillis = cooldownMillis;
        this.lastSpoke = 0;
        this.conversationHistory = new LinkedList<>();
        this.lastInteractionTime = 0;
    }

    /**
     * Determine if this character should respond to the given event.
     * 
     * @param event The game event
     * @return true if this character should respond
     */
    public abstract boolean shouldRespond(GameEvent event);

    /**
     * Generate a prompt for dialogue generation based on the event and context.
     * 
     * @param event The game event
     * @param context Current telemetry data
     * @return Prompt string for the dialogue generator
     */
    public abstract String getPrompt(GameEvent event, TelemetryData context);

    /**
     * Check if this character can speak (not on cooldown).
     * 
     * @return true if enough time has passed since last speech
     */
    public boolean canSpeak() {
        if (!enabled) {
            return false;
        }
        long now = System.currentTimeMillis();
        return (now - lastSpoke) >= cooldownMillis;
    }

    /**
     * Mark that this character has spoken.
     * Updates the lastSpoke timestamp.
     */
    public void markSpoke() {
        this.lastSpoke = System.currentTimeMillis();
        this.lastInteractionTime = System.currentTimeMillis();
    }
    
    /**
     * Add a message to the conversation history.
     * Maintains last 5 exchanges and clears history after 5 minutes of inactivity.
     * 
     * @param message The message to add (player input or character response)
     */
    public void addToConversationHistory(String message) {
        long now = System.currentTimeMillis();
        
        // Clear history if more than 5 minutes since last interaction
        if (now - lastInteractionTime > 300000) { // 5 minutes
            conversationHistory.clear();
        }
        
        conversationHistory.add(message);
        
        // Keep only last 5 exchanges (10 messages: 5 player + 5 character)
        while (conversationHistory.size() > MAX_HISTORY_SIZE * 2) {
            conversationHistory.removeFirst();
        }
        
        lastInteractionTime = now;
    }
    
    /**
     * Get the conversation history for context.
     * 
     * @return List of recent conversation messages
     */
    public List<String> getConversationHistory() {
        return new ArrayList<>(conversationHistory);
    }
    
    /**
     * Clear the conversation history.
     */
    public void clearConversationHistory() {
        conversationHistory.clear();
    }

    // Getters and setters

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getVoiceProfile() {
        return voiceProfile;
    }

    public void setVoiceProfile(String voiceProfile) {
        this.voiceProfile = voiceProfile;
    }

    public String getPersonality() {
        return personality;
    }

    public void setPersonality(String personality) {
        this.personality = personality;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public long getLastSpoke() {
        return lastSpoke;
    }

    public long getCooldownMillis() {
        return cooldownMillis;
    }

    public void setCooldownMillis(long cooldownMillis) {
        this.cooldownMillis = cooldownMillis;
    }

    @Override
    public String toString() {
        return String.format("%s(name=%s, voice=%s, enabled=%s)", 
                getClass().getSimpleName(), name, voiceProfile, enabled);
    }
}
