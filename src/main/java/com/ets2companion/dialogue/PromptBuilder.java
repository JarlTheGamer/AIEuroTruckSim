package com.ets2companion.dialogue;

import com.ets2companion.events.EventType;
import com.ets2companion.events.GameEvent;
import com.ets2companion.telemetry.models.TelemetryData;

import java.util.Map;

/**
 * Builds system and user prompts for dialogue generation.
 * Handles prompt engineering to create concise, contextual prompts for each character type.
 */
public class PromptBuilder {
    
    /**
     * Build a system prompt that defines the character's personality.
     * 
     * @param characterName Name of the character (e.g., "Dispatcher", "Co-Driver")
     * @param personality Personality description from config
     * @return System prompt string
     */
    public static String buildSystemPrompt(String characterName, String personality) {
        return String.format(
            "You are %s, a truck %s. Your personality: %s. " +
            "Keep responses brief and realistic (1-2 sentences max). " +
            "Speak naturally like a real person would over the radio.",
            characterName,
            getCharacterRole(characterName),
            personality
        );
    }
    
    /**
     * Build a user prompt with event context and telemetry data.
     * 
     * @param event The game event that triggered dialogue
     * @param telemetry Current telemetry data
     * @return User prompt string
     */
    public static String buildUserPrompt(GameEvent event, TelemetryData telemetry) {
        StringBuilder prompt = new StringBuilder();
        
        EventType eventType = event.getType();
        Map<String, Object> context = event.getContext();
        
        switch (eventType) {
            case COLLISION:
                prompt.append(buildCollisionPrompt(context, telemetry));
                break;
                
            case SPEEDING:
                prompt.append(buildSpeedingPrompt(context, telemetry));
                break;
                
            case JOB_ACCEPTED:
                prompt.append(buildJobAcceptedPrompt(context));
                break;
                
            case JOB_COMPLETED:
                prompt.append(buildJobCompletedPrompt(context));
                break;
                
            case JOB_LATE:
                prompt.append(buildJobLatePrompt(context));
                break;
                
            case IDLE_DRIVING:
                prompt.append(buildIdleDrivingPrompt(telemetry));
                break;
                
            default:
                prompt.append("The driver is currently driving. Make a brief comment.");
        }
        
        prompt.append(" Generate a short response.");
        
        return prompt.toString();
    }
    
    /**
     * Build prompt for collision events.
     */
    private static String buildCollisionPrompt(Map<String, Object> context, TelemetryData telemetry) {
        float damageIncrease = getFloat(context, "damageIncrease", 0f);
        float totalDamage = getFloat(context, "totalDamage", 0f);
        float speed = getFloat(context, "speed", 0f);
        
        return String.format(
            "The driver just had a collision at %.0f km/h. " +
            "Damage increased by %.1f%% (total damage: %.1f%%). " +
            "React to this collision.",
            speed, damageIncrease, totalDamage
        );
    }
    
    /**
     * Build prompt for speeding events.
     */
    private static String buildSpeedingPrompt(Map<String, Object> context, TelemetryData telemetry) {
        float currentSpeed = getFloat(context, "currentSpeed", 0f);
        float speedLimit = getFloat(context, "speedLimit", 0f);
        float speedOver = getFloat(context, "speedOver", 0f);
        
        return String.format(
            "The driver is speeding: going %.0f km/h in a %.0f km/h zone (%.0f km/h over). " +
            "Warn them about speeding.",
            currentSpeed, speedLimit, speedOver
        );
    }
    
    /**
     * Build prompt for job accepted events.
     */
    private static String buildJobAcceptedPrompt(Map<String, Object> context) {
        String destination = getString(context, "destination", "unknown");
        int income = getInt(context, "income", 0);
        
        return String.format(
            "A new job has been accepted. Destination: %s. Payment: $%d. " +
            "Announce the job details.",
            destination, income
        );
    }
    
    /**
     * Build prompt for job completed events.
     */
    private static String buildJobCompletedPrompt(Map<String, Object> context) {
        String destination = getString(context, "destination", "unknown");
        float finalDamage = getFloat(context, "finalDamage", 0f);
        
        String damageComment = finalDamage < 5 ? "excellent condition" :
                              finalDamage < 15 ? "minor damage" :
                              "significant damage";
        
        return String.format(
            "The driver completed a delivery to %s. Truck condition: %s (%.1f%% damage). " +
            "Comment on the delivery performance.",
            destination, damageComment, finalDamage
        );
    }
    
    /**
     * Build prompt for late delivery events.
     */
    private static String buildJobLatePrompt(Map<String, Object> context) {
        String destination = getString(context, "destination", "unknown");
        long minutesLate = getLong(context, "minutesLate", 0L);
        
        return String.format(
            "The driver is late for the delivery to %s by %d minutes. " +
            "Express concern about the delay.",
            destination, minutesLate
        );
    }
    
    /**
     * Build prompt for idle driving (casual conversation).
     */
    private static String buildIdleDrivingPrompt(TelemetryData telemetry) {
        String destination = telemetry.getJobDestination() != null ? 
                telemetry.getJobDestination() : "the destination";
        float speed = telemetry.getSpeed();
        
        return String.format(
            "The driver has been driving smoothly at %.0f km/h toward %s. " +
            "Make casual conversation or comment on the journey.",
            speed, destination
        );
    }
    
    /**
     * Get the character role description based on character name.
     */
    private static String getCharacterRole(String characterName) {
        String lowerName = characterName.toLowerCase();
        
        if (lowerName.contains("dispatcher")) {
            return "dispatcher who assigns jobs and monitors performance";
        } else if (lowerName.contains("codriver") || lowerName.contains("co-driver")) {
            return "co-driver riding along in the passenger seat";
        } else if (lowerName.contains("navigator")) {
            return "navigation system providing directions";
        } else if (lowerName.contains("driver")) {
            return "driver on the CB radio";
        } else {
            return "companion";
        }
    }
    
    // Helper methods to safely extract values from context map
    
    private static float getFloat(Map<String, Object> context, String key, float defaultValue) {
        Object value = context.get(key);
        if (value instanceof Number) {
            return ((Number) value).floatValue();
        }
        return defaultValue;
    }
    
    private static int getInt(Map<String, Object> context, String key, int defaultValue) {
        Object value = context.get(key);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return defaultValue;
    }
    
    private static long getLong(Map<String, Object> context, String key, long defaultValue) {
        Object value = context.get(key);
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return defaultValue;
    }
    
    private static String getString(Map<String, Object> context, String key, String defaultValue) {
        Object value = context.get(key);
        if (value != null) {
            return value.toString();
        }
        return defaultValue;
    }
}
