package com.ets2companion.characters;

import com.ets2companion.events.EventType;
import com.ets2companion.events.GameEvent;
import com.ets2companion.telemetry.models.TelemetryData;

import java.util.Random;

/**
 * Co-driver character that handles driving-related events.
 * Provides safety warnings, casual conversation, and driving commentary.
 */
public class CoDriver extends Character {
    
    private static final long DEFAULT_COOLDOWN_MS = 7000; // 7 seconds
    private static final long IDLE_CHAT_MIN_INTERVAL_MS = 120000; // 2 minutes
    private static final long IDLE_CHAT_MAX_INTERVAL_MS = 300000; // 5 minutes
    
    private final Random random;
    private long nextIdleChatTime;

    /**
     * Create a new CoDriver character.
     * 
     * @param name Co-driver name
     * @param voiceProfile Voice profile (default: "af_bella")
     * @param personality Personality description
     * @param enabled Whether co-driver is enabled
     */
    public CoDriver(String name, String voiceProfile, String personality, boolean enabled) {
        super(name, voiceProfile, personality, enabled, DEFAULT_COOLDOWN_MS);
        this.random = new Random();
        this.nextIdleChatTime = calculateNextIdleChatTime();
    }

    @Override
    public boolean shouldRespond(GameEvent event) {
        if (!enabled) {
            return false;
        }
        
        EventType type = event.getType();
        
        // Handle idle driving with randomized timing
        if (type == EventType.IDLE_DRIVING) {
            long now = System.currentTimeMillis();
            if (now >= nextIdleChatTime) {
                nextIdleChatTime = calculateNextIdleChatTime();
                return true;
            }
            return false;
        }
        
        return type == EventType.COLLISION || 
               type == EventType.SPEEDING ||
               type == EventType.TRAFFIC_JAM_ENTERED ||
               type == EventType.CRASH_SCENE_APPROACHED ||
               type == EventType.PLAYER_SPEECH_INPUT ||
               type == EventType.AUTOPILOT_REQUESTED ||
               type == EventType.AUTOPILOT_ENDED ||
               type == EventType.AUTOPILOT_COMMENTARY;
    }

    @Override
    public String getPrompt(GameEvent event, TelemetryData context) {
        EventType type = event.getType();
        
        switch (type) {
            case COLLISION:
                return buildCollisionPrompt(event, context);
            case SPEEDING:
                return buildSpeedingPrompt(event, context);
            case IDLE_DRIVING:
                return buildIdleChatPrompt(event, context);
            case TRAFFIC_JAM_ENTERED:
                return buildTrafficJamPrompt(event, context);
            case CRASH_SCENE_APPROACHED:
                return buildCrashScenePrompt(event, context);
            case PLAYER_SPEECH_INPUT:
                return buildPlayerSpeechPrompt(event, context);
            case AUTOPILOT_REQUESTED:
                return buildAutopilotRequestedPrompt(event, context);
            case AUTOPILOT_ENDED:
                return buildAutopilotEndedPrompt(event, context);
            case AUTOPILOT_COMMENTARY:
                return buildAutopilotCommentaryPrompt(event, context);
            default:
                return "";
        }
    }

    private String buildCollisionPrompt(GameEvent event, TelemetryData context) {
        float damage = context.getDamage();
        float speed = context.getSpeed();
        
        String severity;
        if (damage < 5.0f) {
            severity = "minor bump";
        } else if (damage < 15.0f) {
            severity = "collision";
        } else {
            severity = "serious crash";
        }
        
        return String.format(
            "The driver just had a %s at %.0f km/h. Current damage: %.1f%%. " +
            "React to the collision with concern. Keep it brief and natural.",
            severity, speed, damage
        );
    }

    private String buildSpeedingPrompt(GameEvent event, TelemetryData context) {
        float speed = context.getSpeed();
        float speedLimit = context.getSpeedLimit();
        float overspeed = speed - speedLimit;
        
        return String.format(
            "The driver is speeding at %.0f km/h in a %.0f km/h zone (%.0f km/h over). " +
            "Warn them about speeding in a friendly but concerned way. Keep it brief.",
            speed, speedLimit, overspeed
        );
    }

    private String buildIdleChatPrompt(GameEvent event, TelemetryData context) {
        float speed = context.getSpeed();
        String destination = context.getJobDestination();
        
        String[] topics = {
            "Make casual conversation about the scenery or weather.",
            "Comment on how the drive is going so far.",
            "Share a brief trucking story or observation.",
            "Ask how the driver is feeling or if they need a break.",
            "Make a light comment about the road conditions."
        };
        
        String topic = topics[random.nextInt(topics.length)];
        
        return String.format(
            "The driver has been driving smoothly at %.0f km/h%s. " +
            "%s Keep it brief and conversational.",
            speed,
            destination != null ? " heading to " + destination : "",
            topic
        );
    }

    private String buildTrafficJamPrompt(GameEvent event, TelemetryData context) {
        int severity = (Integer) event.getContextValue("severity");
        String jamType = (String) event.getContextValue("type");
        long estimatedDuration = (Long) event.getContextValue("estimatedDuration");
        
        int durationMinutes = (int) (estimatedDuration / 60);
        
        return String.format(
            "The driver just entered a traffic jam. Type: %s. Severity: %d/5. " +
            "Estimated delay: %d minutes. Current speed: %.0f km/h. " +
            "Comment on the traffic situation and estimated delay. Keep it brief and conversational.",
            jamType.toLowerCase().replace('_', ' '), severity, durationMinutes, context.getSpeed()
        );
    }

    private String buildCrashScenePrompt(GameEvent event, TelemetryData context) {
        Object incidentObj = event.getContext().get("incident");
        double distanceKm = (Double) event.getContext().get("distance_km");
        
        if (incidentObj == null) {
            return "";
        }
        
        // Use reflection or cast to get incident details
        String incidentType = "an incident";
        int severity = 1;
        
        try {
            // Try to get incident details
            java.lang.reflect.Method getTypeMethod = incidentObj.getClass().getMethod("getType");
            java.lang.reflect.Method getSeverityMethod = incidentObj.getClass().getMethod("getSeverity");
            
            Object typeObj = getTypeMethod.invoke(incidentObj);
            severity = (Integer) getSeverityMethod.invoke(incidentObj);
            
            // Convert type to readable string
            String typeStr = typeObj.toString();
            switch (typeStr) {
                case "COLLISION":
                    incidentType = "an accident";
                    break;
                case "JACKKNIFE":
                    incidentType = "a jackknifed truck";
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
        
        String severityNote;
        if (severity == 1) {
            severityNote = "on the shoulder";
        } else if (severity == 2) {
            severityNote = "blocking one lane";
        } else {
            severityNote = "blocking multiple lanes";
        }
        
        return String.format(
            "The driver is approaching %s ahead (%.1f km away). It's %s. " +
            "Current speed: %.0f km/h. " +
            "React to the visible crash scene. Keep it brief and natural.",
            incidentType, distanceKm, severityNote, context.getSpeed()
        );
    }

    private String buildPlayerSpeechPrompt(GameEvent event, TelemetryData context) {
        String playerText = (String) event.getContext().get("text");
        
        StringBuilder prompt = new StringBuilder();
        prompt.append("The driver just said: \"").append(playerText).append("\"\n");
        
        // Add conversation history for context
        if (!conversationHistory.isEmpty()) {
            prompt.append("\nRecent conversation:\n");
            for (String message : conversationHistory) {
                prompt.append(message).append("\n");
            }
        }
        
        // Add current driving context
        prompt.append(String.format(
            "\nCurrent situation: Speed %.0f km/h, ",
            context.getSpeed()
        ));
        
        if (context.isJobActive() && context.getJobDestination() != null) {
            prompt.append("heading to ").append(context.getJobDestination());
        } else {
            prompt.append("no active job");
        }
        
        prompt.append("\n\nRespond naturally as a friendly co-driver. Keep it brief and conversational.");
        
        return prompt.toString();
    }

    private String buildAutopilotRequestedPrompt(GameEvent event, TelemetryData context) {
        String destination = context.getJobDestination();
        float speed = context.getSpeed();
        
        StringBuilder prompt = new StringBuilder();
        prompt.append("The driver has requested autopilot mode. You (the co-driver) are now taking control of the truck. ");
        
        if (destination != null && !destination.isEmpty()) {
            prompt.append(String.format("Current destination: %s. ", destination));
        }
        
        prompt.append(String.format("Current speed: %.0f km/h. ", speed));
        
        // Add route information if available
        Object routeObj = event.getContext().get("route");
        if (routeObj != null) {
            try {
                java.lang.reflect.Method getTotalDistanceMethod = routeObj.getClass().getMethod("getTotalDistance");
                double totalDistance = (Double) getTotalDistanceMethod.invoke(routeObj);
                prompt.append(String.format("Route distance: %.1f km. ", totalDistance / 1000.0));
            } catch (Exception e) {
                // Ignore if reflection fails
            }
        }
        
        prompt.append("Acknowledge that you're taking over and will drive safely. Keep it brief and reassuring.");
        
        return prompt.toString();
    }

    private String buildAutopilotEndedPrompt(GameEvent event, TelemetryData context) {
        String reason = (String) event.getContext().get("reason");
        float speed = context.getSpeed();
        
        StringBuilder prompt = new StringBuilder();
        prompt.append("Autopilot has ended and control is being returned to the driver. ");
        
        if (reason != null) {
            switch (reason) {
                case "destination_reached":
                    prompt.append("We've arrived at the destination. ");
                    break;
                case "player_input":
                    prompt.append("The driver has taken back control. ");
                    break;
                case "off_route":
                    prompt.append("We went off route. ");
                    break;
                default:
                    break;
            }
        }
        
        prompt.append(String.format("Current speed: %.0f km/h. ", speed));
        prompt.append("Acknowledge the handoff back to the driver. Keep it brief and natural.");
        
        return prompt.toString();
    }

    private String buildAutopilotCommentaryPrompt(GameEvent event, TelemetryData context) {
        float speed = context.getSpeed();
        String destination = context.getJobDestination();
        
        StringBuilder prompt = new StringBuilder();
        prompt.append("You (the co-driver) are currently driving the truck in autopilot mode. ");
        prompt.append(String.format("Current speed: %.0f km/h. ", speed));
        
        if (destination != null && !destination.isEmpty()) {
            prompt.append(String.format("Heading to: %s. ", destination));
        }
        
        // Add route information if available
        Object remainingDistanceObj = event.getContext().get("remaining_distance");
        if (remainingDistanceObj != null) {
            double remainingKm = (Double) remainingDistanceObj / 1000.0;
            prompt.append(String.format("Remaining distance: %.1f km. ", remainingKm));
        }
        
        // Add upcoming waypoint information if available
        String upcomingInstruction = (String) event.getContext().get("upcoming_instruction");
        if (upcomingInstruction != null && !upcomingInstruction.isEmpty()) {
            prompt.append(String.format("Next instruction: %s. ", upcomingInstruction));
        }
        
        String[] commentaryTopics = {
            "Comment on the route or driving conditions.",
            "Make a casual observation about the scenery.",
            "Mention how the drive is progressing.",
            "Comment on the road ahead or traffic.",
            "Share a brief thought about the journey."
        };
        
        String topic = commentaryTopics[random.nextInt(commentaryTopics.length)];
        prompt.append(topic).append(" Keep it brief and conversational.");
        
        return prompt.toString();
    }

    /**
     * Calculate the next time for idle chat based on randomized interval.
     */
    private long calculateNextIdleChatTime() {
        long interval = IDLE_CHAT_MIN_INTERVAL_MS + 
                       (long) (random.nextDouble() * (IDLE_CHAT_MAX_INTERVAL_MS - IDLE_CHAT_MIN_INTERVAL_MS));
        return System.currentTimeMillis() + interval;
    }
}
