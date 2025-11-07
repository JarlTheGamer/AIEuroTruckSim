package com.ets2companion.characters;

import com.ets2companion.events.EventType;
import com.ets2companion.events.GameEvent;
import com.ets2companion.telemetry.models.TelemetryData;

/**
 * Navigator character that provides turn-by-turn navigation instructions.
 * Uses a professional GPS-style voice and personality.
 */
public class Navigator extends Character {
    
    private static final long DEFAULT_COOLDOWN_MS = 5000; // 5 seconds

    /**
     * Create a new Navigator character.
     * 
     * @param name Navigator name
     * @param voiceProfile Voice profile (default: "am_michael")
     * @param personality Personality description
     * @param enabled Whether navigator is enabled
     */
    public Navigator(String name, String voiceProfile, String personality, boolean enabled) {
        super(name, voiceProfile, personality, enabled, DEFAULT_COOLDOWN_MS);
    }

    @Override
    public boolean shouldRespond(GameEvent event) {
        if (!enabled) {
            return false;
        }
        
        return event.getType() == EventType.NAVIGATION_TURN ||
               event.getType() == EventType.CRASH_AHEAD ||
               event.getType() == EventType.PLAYER_SPEECH_INPUT;
    }

    @Override
    public String getPrompt(GameEvent event, TelemetryData context) {
        EventType type = event.getType();
        
        if (type == EventType.PLAYER_SPEECH_INPUT) {
            return buildPlayerSpeechPrompt(event, context);
        }
        
        if (type == EventType.CRASH_AHEAD) {
            return buildIncidentPrompt(event, context);
        }
        
        if (type != EventType.NAVIGATION_TURN) {
            return "";
        }
        
        // Extract navigation instruction from event context
        String instruction = (String) event.getContextValue("instruction");
        Double distance = (Double) event.getContextValue("distance");
        
        if (instruction == null) {
            instruction = "continue ahead";
        }
        
        if (distance == null) {
            distance = 500.0; // Default distance
        }
        
        return buildNavigationPrompt(instruction, distance);
    }

    private String buildNavigationPrompt(String instruction, double distanceMeters) {
        String distanceDesc;
        
        if (distanceMeters < 100) {
            distanceDesc = "now";
        } else if (distanceMeters < 300) {
            distanceDesc = String.format("in %.0f meters", distanceMeters);
        } else if (distanceMeters < 1000) {
            distanceDesc = String.format("in %.0f meters", distanceMeters);
        } else {
            double distanceKm = distanceMeters / 1000.0;
            distanceDesc = String.format("in %.1f kilometers", distanceKm);
        }
        
        return String.format(
            "Provide a clear navigation instruction: '%s' %s. " +
            "Use professional GPS-style language. Keep it brief and clear.",
            instruction, distanceDesc
        );
    }

    private String buildIncidentPrompt(GameEvent event, TelemetryData context) {
        Object incidentObj = event.getContext().get("incident");
        double distanceKm = (Double) event.getContext().get("distance_km");
        
        if (incidentObj == null) {
            return "";
        }
        
        // Get incident details
        String incidentType = "an incident";
        int severity = 1;
        
        try {
            java.lang.reflect.Method getTypeMethod = incidentObj.getClass().getMethod("getType");
            java.lang.reflect.Method getSeverityMethod = incidentObj.getClass().getMethod("getSeverity");
            
            Object typeObj = getTypeMethod.invoke(incidentObj);
            severity = (Integer) getSeverityMethod.invoke(incidentObj);
            
            String typeStr = typeObj.toString();
            switch (typeStr) {
                case "COLLISION":
                    incidentType = "an accident";
                    break;
                case "JACKKNIFE":
                    incidentType = "a jackknifed vehicle";
                    break;
                case "BREAKDOWN":
                    incidentType = "a breakdown";
                    break;
                case "ROLLOVER":
                    incidentType = "a rollover";
                    break;
            }
        } catch (Exception e) {
            // Fallback if reflection fails
        }
        
        String laneInfo;
        String suggestion;
        
        if (severity == 1) {
            laneInfo = "on the shoulder";
            suggestion = "Continue in current lane.";
        } else if (severity == 2) {
            laneInfo = "blocking the right lane";
            suggestion = "Move to the left lane when safe.";
        } else {
            laneInfo = "blocking multiple lanes";
            suggestion = "Expect delays. Reduce speed and proceed with caution.";
        }
        
        return String.format(
            "Announce %s ahead at %.1f kilometers. It's %s. %s " +
            "Use professional GPS-style language. Keep it brief and clear.",
            incidentType, distanceKm, laneInfo, suggestion
        );
    }
    
    private String buildPlayerSpeechPrompt(GameEvent event, TelemetryData context) {
        String playerText = (String) event.getContext().get("text");
        
        StringBuilder prompt = new StringBuilder();
        prompt.append("The driver asked: \"").append(playerText).append("\"\n");
        
        // Add conversation history for context
        if (!conversationHistory.isEmpty()) {
            prompt.append("\nRecent conversation:\n");
            for (String message : conversationHistory) {
                prompt.append(message).append("\n");
            }
        }
        
        // Add navigation context
        if (context.isJobActive() && context.getJobDestination() != null) {
            prompt.append("\nCurrent destination: ").append(context.getJobDestination());
        }
        
        prompt.append("\n\nRespond as a professional GPS navigator. Provide helpful navigation information. Keep it brief and clear.");
        
        return prompt.toString();
    }
}
