package com.ets2companion.events;

import com.ets2companion.telemetry.models.TelemetryData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Detects game events by comparing telemetry data snapshots.
 * Identifies changes in game state such as collisions, speeding, job status changes, etc.
 */
public class EventDetector {
    private static final Logger logger = LoggerFactory.getLogger(EventDetector.class);
    
    // Thresholds for event detection
    private static final float DAMAGE_THRESHOLD = 0.1f;  // Minimum damage increase to detect collision (0.1%)
    private static final long IDLE_THRESHOLD_MS = 120000; // 2 minutes without events = idle driving
    
    private long lastEventTimestamp;
    private boolean wasJobActive;
    private String previousJobDestination;

    public EventDetector() {
        this.lastEventTimestamp = System.currentTimeMillis();
        this.wasJobActive = false;
        this.previousJobDestination = null;
    }

    /**
     * Detect events by comparing previous and current telemetry snapshots.
     * This method should be called at each telemetry poll (10Hz).
     * 
     * @param previous Previous telemetry snapshot (can be null on first call)
     * @param current Current telemetry snapshot
     * @return List of detected events (empty if no events detected)
     */
    public List<GameEvent> detectEvents(TelemetryData previous, TelemetryData current) {
        List<GameEvent> events = new ArrayList<>();
        
        if (current == null) {
            return events;
        }
        
        // Skip detection if game is paused
        if (current.isPaused()) {
            return events;
        }
        
        long currentTime = current.getTimestamp();
        
        // If no previous data, just initialize state
        if (previous == null) {
            wasJobActive = current.isJobActive();
            previousJobDestination = current.getJobDestination();
            return events;
        }
        
        // Detect collision (damage increase)
        GameEvent collisionEvent = detectCollision(previous, current, currentTime);
        if (collisionEvent != null) {
            events.add(collisionEvent);
            lastEventTimestamp = currentTime;
        }
        
        // Detect speeding
        GameEvent speedingEvent = detectSpeeding(current, currentTime);
        if (speedingEvent != null) {
            events.add(speedingEvent);
            lastEventTimestamp = currentTime;
        }
        
        // Detect job status changes
        List<GameEvent> jobEvents = detectJobStatusChanges(previous, current, currentTime);
        if (!jobEvents.isEmpty()) {
            events.addAll(jobEvents);
            lastEventTimestamp = currentTime;
        }
        
        // Detect idle driving (only if no other events detected)
        if (events.isEmpty()) {
            GameEvent idleEvent = detectIdleDriving(current, currentTime);
            if (idleEvent != null) {
                events.add(idleEvent);
                lastEventTimestamp = currentTime;
            }
        }
        
        // Update state for next comparison
        wasJobActive = current.isJobActive();
        previousJobDestination = current.getJobDestination();
        
        return events;
    }

    /**
     * Detect collision events by checking for damage increase.
     */
    private GameEvent detectCollision(TelemetryData previous, TelemetryData current, long timestamp) {
        float damageIncrease = current.getDamage() - previous.getDamage();
        
        if (damageIncrease > DAMAGE_THRESHOLD) {
            logger.debug("Collision detected: damage increased by {:.2f}%", damageIncrease);
            
            Map<String, Object> context = new HashMap<>();
            context.put("damageIncrease", damageIncrease);
            context.put("totalDamage", current.getDamage());
            context.put("speed", current.getSpeed());
            
            return new GameEvent(EventType.COLLISION, timestamp, context);
        }
        
        return null;
    }

    /**
     * Detect speeding events when speed exceeds the speed limit.
     */
    private GameEvent detectSpeeding(TelemetryData current, long timestamp) {
        // Only detect speeding if there's a speed limit set and vehicle is moving
        if (current.getSpeedLimit() > 0 && current.getSpeed() > current.getSpeedLimit()) {
            float speedOver = current.getSpeed() - current.getSpeedLimit();
            
            logger.debug("Speeding detected: {} km/h over limit", speedOver);
            
            Map<String, Object> context = new HashMap<>();
            context.put("currentSpeed", current.getSpeed());
            context.put("speedLimit", current.getSpeedLimit());
            context.put("speedOver", speedOver);
            
            return new GameEvent(EventType.SPEEDING, timestamp, context);
        }
        
        return null;
    }

    /**
     * Detect job status changes (accepted, completed, late).
     */
    private List<GameEvent> detectJobStatusChanges(TelemetryData previous, TelemetryData current, long timestamp) {
        List<GameEvent> jobEvents = new ArrayList<>();
        
        // Detect job accepted (job became active)
        if (!wasJobActive && current.isJobActive()) {
            logger.info("Job accepted: destination={}", current.getJobDestination());
            
            Map<String, Object> context = new HashMap<>();
            context.put("destination", current.getJobDestination());
            context.put("deadline", current.getJobDeadline());
            context.put("income", current.getJobIncome());
            
            jobEvents.add(new GameEvent(EventType.JOB_ACCEPTED, timestamp, context));
        }
        
        // Detect job completed (job became inactive, or destination changed)
        if (wasJobActive && !current.isJobActive()) {
            logger.info("Job completed: destination={}", previousJobDestination);
            
            Map<String, Object> context = new HashMap<>();
            context.put("destination", previousJobDestination);
            context.put("finalDamage", current.getDamage());
            
            jobEvents.add(new GameEvent(EventType.JOB_COMPLETED, timestamp, context));
        }
        
        // Detect late delivery (job is active and past deadline)
        if (current.isJobActive() && current.getJobDeadline() > 0) {
            if (timestamp > current.getJobDeadline()) {
                // Only trigger once when we first detect being late
                if (previous.getJobDeadline() > 0 && previous.getTimestamp() <= previous.getJobDeadline()) {
                    long minutesLate = (timestamp - current.getJobDeadline()) / 60000;
                    logger.warn("Job is late by {} minutes", minutesLate);
                    
                    Map<String, Object> context = new HashMap<>();
                    context.put("destination", current.getJobDestination());
                    context.put("minutesLate", minutesLate);
                    context.put("deadline", current.getJobDeadline());
                    
                    jobEvents.add(new GameEvent(EventType.JOB_LATE, timestamp, context));
                }
            }
        }
        
        return jobEvents;
    }

    /**
     * Detect idle driving when no events have occurred for an extended period.
     */
    private GameEvent detectIdleDriving(TelemetryData current, long timestamp) {
        long timeSinceLastEvent = timestamp - lastEventTimestamp;
        
        // Only trigger idle event if vehicle is moving and enough time has passed
        if (timeSinceLastEvent > IDLE_THRESHOLD_MS && current.getSpeed() > 10) {
            logger.debug("Idle driving detected: {} seconds since last event", timeSinceLastEvent / 1000);
            
            Map<String, Object> context = new HashMap<>();
            context.put("timeSinceLastEvent", timeSinceLastEvent);
            context.put("currentSpeed", current.getSpeed());
            context.put("destination", current.getJobDestination());
            
            return new GameEvent(EventType.IDLE_DRIVING, timestamp, context);
        }
        
        return null;
    }

    /**
     * Reset the idle timer (useful when manually triggering events).
     */
    public void resetIdleTimer() {
        this.lastEventTimestamp = System.currentTimeMillis();
    }

    /**
     * Get the timestamp of the last detected event.
     */
    public long getLastEventTimestamp() {
        return lastEventTimestamp;
    }
}
