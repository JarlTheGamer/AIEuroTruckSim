package com.ets2companion.aidrivers;

import com.ets2companion.characters.AIDriver;
import com.ets2companion.events.EventType;
import com.ets2companion.events.GameEvent;
import com.ets2companion.telemetry.models.Position;
import com.ets2companion.telemetry.models.TelemetryData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Detects proximity events between the player and AI drivers.
 * Generates events for nearby drivers and passing maneuvers.
 */
public class ProximityDetector {
    
    private static final Logger logger = LoggerFactory.getLogger(ProximityDetector.class);
    
    private static final double NEARBY_THRESHOLD_METERS = 500.0;
    private static final double PASSING_THRESHOLD_METERS = 50.0;
    private static final double PASSING_SPEED_DIFF_THRESHOLD = 5.0; // km/h
    
    // Track previous positions to detect passing
    private final Map<String, DriverState> previousStates;

    /**
     * Create a new proximity detector.
     */
    public ProximityDetector() {
        this.previousStates = new HashMap<>();
    }

    /**
     * Detect proximity events for all AI drivers.
     * 
     * @param telemetry Current telemetry data
     * @param aiDrivers List of active AI drivers
     * @return List of detected proximity events
     */
    public List<GameEvent> detectEvents(TelemetryData telemetry, Collection<AIDriver> aiDrivers) {
        List<GameEvent> events = new ArrayList<>();
        Position playerPosition = telemetry.getPosition();
        float playerSpeed = telemetry.getSpeed();
        
        for (AIDriver driver : aiDrivers) {
            double distance = driver.distanceToPlayer(playerPosition);
            String truckId = driver.getTruckId();
            
            // Get previous state
            DriverState prevState = previousStates.get(truckId);
            
            // Detect nearby event
            if (distance <= NEARBY_THRESHOLD_METERS) {
                // Only trigger if newly nearby (not already nearby)
                if (prevState == null || prevState.distance > NEARBY_THRESHOLD_METERS) {
                    events.add(createNearbyEvent(driver, distance));
                    logger.debug("AI driver {} is nearby ({:.0f}m)", driver.getName(), distance);
                }
            }
            
            // Detect passing event
            if (distance <= PASSING_THRESHOLD_METERS && prevState != null) {
                PassingType passingType = detectPassing(prevState, distance, playerSpeed);
                if (passingType != PassingType.NONE) {
                    events.add(createPassingEvent(driver, distance, passingType));
                    logger.debug("Passing event: {} - {}", driver.getName(), passingType);
                }
            }
            
            // Update state
            previousStates.put(truckId, new DriverState(distance, playerSpeed, System.currentTimeMillis()));
        }
        
        // Clean up states for removed drivers
        cleanupStates(aiDrivers);
        
        return events;
    }

    /**
     * Detect if a passing maneuver is occurring.
     * 
     * @param prevState Previous driver state
     * @param currentDistance Current distance to driver
     * @param playerSpeed Current player speed
     * @return Type of passing detected
     */
    private PassingType detectPassing(DriverState prevState, double currentDistance, float playerSpeed) {
        // Check if distance is changing significantly
        double distanceChange = currentDistance - prevState.distance;
        double speedDiff = Math.abs(playerSpeed - prevState.playerSpeed);
        
        // Player is passing if getting closer and moving faster
        if (distanceChange < -5 && speedDiff > PASSING_SPEED_DIFF_THRESHOLD) {
            return PassingType.PLAYER_PASSING;
        }
        
        // AI is passing if getting farther and player moving slower
        if (distanceChange > 5 && speedDiff > PASSING_SPEED_DIFF_THRESHOLD) {
            return PassingType.AI_PASSING;
        }
        
        return PassingType.NONE;
    }

    /**
     * Create a nearby event.
     * 
     * @param driver AI driver
     * @param distance Distance to player
     * @return Game event
     */
    private GameEvent createNearbyEvent(AIDriver driver, double distance) {
        Map<String, Object> context = new HashMap<>();
        context.put("driverId", driver.getTruckId());
        context.put("driverName", driver.getName());
        context.put("distance", distance);
        
        return new GameEvent(EventType.AI_DRIVER_NEARBY, context);
    }

    /**
     * Create a passing event.
     * 
     * @param driver AI driver
     * @param distance Distance to player
     * @param passingType Type of passing
     * @return Game event
     */
    private GameEvent createPassingEvent(AIDriver driver, double distance, PassingType passingType) {
        Map<String, Object> context = new HashMap<>();
        context.put("driverId", driver.getTruckId());
        context.put("driverName", driver.getName());
        context.put("distance", distance);
        context.put("playerPassing", passingType == PassingType.PLAYER_PASSING);
        
        return new GameEvent(EventType.AI_DRIVER_PASSING, context);
    }

    /**
     * Clean up states for drivers that no longer exist.
     * 
     * @param activeDrivers Current active drivers
     */
    private void cleanupStates(Collection<AIDriver> activeDrivers) {
        Set<String> activeTruckIds = new HashSet<>();
        for (AIDriver driver : activeDrivers) {
            activeTruckIds.add(driver.getTruckId());
        }
        
        previousStates.keySet().removeIf(id -> !activeTruckIds.contains(id));
    }

    /**
     * Calculate distance between player and AI driver.
     * 
     * @param playerPosition Player position
     * @param driverPosition AI driver position
     * @return Distance in meters
     */
    public double calculateDistance(Position playerPosition, Position driverPosition) {
        return playerPosition.distanceTo(driverPosition);
    }

    /**
     * Check if an AI driver is within proximity range.
     * 
     * @param playerPosition Player position
     * @param driverPosition AI driver position
     * @return True if within range
     */
    public boolean isNearby(Position playerPosition, Position driverPosition) {
        return calculateDistance(playerPosition, driverPosition) <= NEARBY_THRESHOLD_METERS;
    }

    /**
     * Reset all tracked states.
     */
    public void reset() {
        previousStates.clear();
    }

    /**
     * Internal class to track driver state between updates.
     */
    private static class DriverState {
        final double distance;
        final float playerSpeed;
        final long timestamp;

        DriverState(double distance, float playerSpeed, long timestamp) {
            this.distance = distance;
            this.playerSpeed = playerSpeed;
            this.timestamp = timestamp;
        }
    }

    /**
     * Enum for passing event types.
     */
    private enum PassingType {
        NONE,
        PLAYER_PASSING,
        AI_PASSING
    }
}
