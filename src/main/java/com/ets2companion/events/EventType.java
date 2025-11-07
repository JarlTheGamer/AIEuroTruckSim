package com.ets2companion.events;

/**
 * Enum representing all possible game event types that can be detected
 * from telemetry data changes.
 */
public enum EventType {
    /**
     * Collision detected via damage increase
     */
    COLLISION,
    
    /**
     * Speed exceeds the current speed limit
     */
    SPEEDING,
    
    /**
     * Player has accepted a new job
     */
    JOB_ACCEPTED,
    
    /**
     * Player has completed a job delivery
     */
    JOB_COMPLETED,
    
    /**
     * Player is late for a delivery (past deadline)
     */
    JOB_LATE,
    
    /**
     * No events detected for extended period (triggers casual conversation)
     */
    IDLE_DRIVING,
    
    /**
     * Player has requested autopilot mode
     */
    AUTOPILOT_REQUESTED,
    
    /**
     * Autopilot mode has ended, control returned to player
     */
    AUTOPILOT_ENDED,
    
    /**
     * Upcoming navigation turn or exit
     */
    NAVIGATION_TURN,
    
    /**
     * Another AI truck driver is nearby (within proximity radius)
     */
    AI_DRIVER_NEARBY,
    
    /**
     * AI truck driver is overtaking or being overtaken
     */
    AI_DRIVER_PASSING,
    
    /**
     * Player has spoken via microphone (voice input)
     */
    PLAYER_SPEECH_INPUT,
    
    /**
     * Player has entered a traffic jam (congestion detected)
     */
    TRAFFIC_JAM_ENTERED,
    
    /**
     * Traffic jam has cleared and traffic is moving again
     */
    TRAFFIC_JAM_CLEARED,
    
    /**
     * Crash or incident detected ahead on route
     */
    CRASH_AHEAD,
    
    /**
     * Player is approaching a visible crash scene
     */
    CRASH_SCENE_APPROACHED,
    
    /**
     * Autopilot is active and co-driver provides periodic commentary
     */
    AUTOPILOT_COMMENTARY
}
