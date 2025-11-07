package com.ets2companion.characters;

import com.ets2companion.events.EventType;
import com.ets2companion.events.GameEvent;
import com.ets2companion.telemetry.models.Position;
import com.ets2companion.telemetry.models.TelemetryData;

/**
 * AI Driver character representing other truck drivers on the road.
 * Each AI driver has a unique personality and voice, and can engage in CB radio chatter.
 */
public class AIDriver extends Character {
    
    private static final long DEFAULT_COOLDOWN_MS = 10000; // 10 seconds
    
    private final String truckId;
    private Position position;
    private String route;

    /**
     * Create a new AI Driver character.
     * 
     * @param name Driver name
     * @param truckId Unique truck identifier
     * @param voiceProfile Voice profile assigned from pool
     * @param personality Unique personality description
     * @param position Current position
     */
    public AIDriver(String name, String truckId, String voiceProfile, String personality, Position position) {
        super(name, voiceProfile, personality, true, DEFAULT_COOLDOWN_MS);
        this.truckId = truckId;
        this.position = position;
        this.route = "unknown";
    }

    @Override
    public boolean shouldRespond(GameEvent event) {
        if (!enabled) {
            return false;
        }
        
        EventType type = event.getType();
        
        // Check if this specific AI driver is involved in the event
        if (type == EventType.AI_DRIVER_NEARBY || type == EventType.AI_DRIVER_PASSING) {
            String eventDriverId = (String) event.getContextValue("driverId");
            return truckId.equals(eventDriverId);
        }
        
        // For player speech, check if this driver is the target
        if (type == EventType.PLAYER_SPEECH_INPUT) {
            String targetCharacter = (String) event.getContext().get("targetCharacter");
            return name.equals(targetCharacter);
        }
        
        return false;
    }

    @Override
    public String getPrompt(GameEvent event, TelemetryData context) {
        EventType type = event.getType();
        
        switch (type) {
            case AI_DRIVER_NEARBY:
                return buildNearbyPrompt(event, context);
            case AI_DRIVER_PASSING:
                return buildPassingPrompt(event, context);
            case PLAYER_SPEECH_INPUT:
                return buildPlayerSpeechPrompt(event, context);
            default:
                return "";
        }
    }

    private String buildNearbyPrompt(GameEvent event, TelemetryData context) {
        double distance = (Double) event.getContextValue("distance");
        
        return String.format(
            "You are %s, a truck driver nearby (%.0f meters away). " +
            "Make a brief CB radio greeting or comment. Keep it casual and trucker-like.",
            name, distance
        );
    }

    private String buildPassingPrompt(GameEvent event, TelemetryData context) {
        boolean playerPassing = (Boolean) event.getContextValue("playerPassing");
        
        if (playerPassing) {
            return String.format(
                "You are %s, a truck driver being passed by another trucker. " +
                "Make a brief CB radio comment as they pass. Keep it casual.",
                name
            );
        } else {
            return String.format(
                "You are %s, a truck driver passing another trucker. " +
                "Make a brief CB radio comment as you pass. Keep it casual.",
                name
            );
        }
    }
    
    private String buildPlayerSpeechPrompt(GameEvent event, TelemetryData context) {
        String playerText = (String) event.getContext().get("text");
        
        StringBuilder prompt = new StringBuilder();
        prompt.append("You are ").append(name).append(", a truck driver on the CB radio. ");
        prompt.append("Another driver just said: \"").append(playerText).append("\"\n");
        
        // Add conversation history for context
        if (!conversationHistory.isEmpty()) {
            prompt.append("\nRecent CB conversation:\n");
            for (String message : conversationHistory) {
                prompt.append(message).append("\n");
            }
        }
        
        prompt.append("\nRespond naturally over the CB radio. Keep it brief and trucker-like.");
        
        return prompt.toString();
    }

    // Getters and setters

    public String getTruckId() {
        return truckId;
    }

    public Position getPosition() {
        return position;
    }

    public void setPosition(Position position) {
        this.position = position;
    }

    public String getRoute() {
        return route;
    }

    public void setRoute(String route) {
        this.route = route;
    }

    /**
     * Calculate distance to player position.
     * 
     * @param playerPosition Player's current position
     * @return Distance in meters
     */
    public double distanceToPlayer(Position playerPosition) {
        return position.distanceTo(playerPosition);
    }

    @Override
    public String toString() {
        return String.format("AIDriver(name=%s, truckId=%s, voice=%s, position=%s)", 
                name, truckId, voiceProfile, position);
    }
}
