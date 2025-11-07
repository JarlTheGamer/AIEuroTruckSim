package com.ets2companion.traffic;

import com.ets2companion.characters.AIDriver;
import com.ets2companion.events.EventType;
import com.ets2companion.events.GameEvent;
import com.ets2companion.telemetry.models.Position;
import com.ets2companion.telemetry.models.TelemetryData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Manages traffic jam events and AI truck spawning.
 * 
 * <p>Responsibilities:
 * <ul>
 *   <li>Detect traffic congestion using CongestionDetector</li>
 *   <li>Create and manage traffic jam events</li>
 *   <li>Spawn AI trucks using TrafficSpawner</li>
 *   <li>Generate TRAFFIC_JAM_ENTERED and TRAFFIC_JAM_CLEARED events</li>
 *   <li>Gradually despawn trucks as player passes and traffic clears</li>
 * </ul>
 */
public class TrafficManager {
    
    private static final Logger logger = LoggerFactory.getLogger(TrafficManager.class);
    
    private static final long MIN_DURATION_MS = 2 * 60 * 1000; // 2 minutes
    private static final long MAX_DURATION_MS = 10 * 60 * 1000; // 10 minutes
    private static final double DESPAWN_DISTANCE = 100.0; // meters behind player
    
    private final CongestionDetector congestionDetector;
    private final TrafficSpawner trafficSpawner;
    private final List<TrafficJam> activeJams;
    private boolean playerInJam = false;

    public TrafficManager() {
        this.congestionDetector = new CongestionDetector();
        this.trafficSpawner = new TrafficSpawner();
        this.activeJams = new ArrayList<>();
    }

    /**
     * Update traffic manager state based on current telemetry.
     * 
     * @param telemetry Current telemetry data
     * @return List of generated events
     */
    public List<GameEvent> update(TelemetryData telemetry) {
        List<GameEvent> events = new ArrayList<>();
        
        // Check for congestion
        boolean inCongestion = congestionDetector.isInCongestion(telemetry);
        
        // Handle congestion state changes
        if (inCongestion && !playerInJam) {
            // Player just entered congestion
            events.add(handleCongestionEntered(telemetry));
            playerInJam = true;
        } else if (!inCongestion && playerInJam) {
            // Player exited congestion
            events.add(handleCongestionCleared(telemetry));
            playerInJam = false;
        }
        
        // Update active traffic jams
        updateActiveJams(telemetry);
        
        return events;
    }

    /**
     * Handle player entering congestion.
     * 
     * @param telemetry Current telemetry data
     * @return TRAFFIC_JAM_ENTERED event
     */
    private GameEvent handleCongestionEntered(TelemetryData telemetry) {
        logger.info("Player entered traffic jam");
        
        // Estimate severity
        int severity = congestionDetector.estimateSeverity(telemetry.getSpeed(), telemetry.getSpeedLimit());
        
        // Determine jam type (for now, mostly random)
        TrafficJamType type = determineJamType();
        
        // Calculate duration based on type
        long duration = calculateDuration(type);
        
        // Create traffic jam
        TrafficJam jam = createTrafficJam(telemetry.getPosition(), type, severity, duration);
        
        // Create event
        Map<String, Object> context = new HashMap<>();
        context.put("jamId", jam.getId());
        context.put("severity", severity);
        context.put("type", type.toString());
        context.put("estimatedDuration", duration / 1000); // seconds
        
        return new GameEvent(EventType.TRAFFIC_JAM_ENTERED, context);
    }

    /**
     * Handle player exiting congestion.
     * 
     * @param telemetry Current telemetry data
     * @return TRAFFIC_JAM_CLEARED event
     */
    private GameEvent handleCongestionCleared(TelemetryData telemetry) {
        logger.info("Traffic jam cleared");
        
        Map<String, Object> context = new HashMap<>();
        context.put("message", "Traffic is moving again");
        
        return new GameEvent(EventType.TRAFFIC_JAM_CLEARED, context);
    }

    /**
     * Create a new traffic jam event.
     * 
     * @param location Location of the jam
     * @param type Type of jam
     * @param severity Severity level (1-5)
     * @param duration Duration in milliseconds
     * @return Created traffic jam
     */
    public TrafficJam createTrafficJam(Position location, TrafficJamType type, int severity, long duration) {
        TrafficJam jam = new TrafficJam(location, type, severity, duration);
        
        // Spawn AI trucks
        List<AIDriver> spawnedTrucks = trafficSpawner.spawnTrafficTrucks(location, severity, location);
        for (AIDriver driver : spawnedTrucks) {
            jam.addSpawnedDriver(driver);
        }
        
        activeJams.add(jam);
        logger.info("Created traffic jam: {}", jam);
        
        return jam;
    }

    /**
     * Update all active traffic jams.
     * 
     * @param telemetry Current telemetry data
     */
    private void updateActiveJams(TelemetryData telemetry) {
        Iterator<TrafficJam> iterator = activeJams.iterator();
        
        while (iterator.hasNext()) {
            TrafficJam jam = iterator.next();
            
            // Check if jam has expired
            if (jam.hasExpired()) {
                logger.info("Traffic jam expired: {}", jam.getId());
                jam.setActive(false);
                iterator.remove();
                continue;
            }
            
            // Despawn trucks that are behind the player
            despawnPassedTrucks(jam, telemetry.getPosition());
        }
    }

    /**
     * Despawn trucks that the player has passed.
     * 
     * @param jam Traffic jam to check
     * @param playerPosition Current player position
     */
    private void despawnPassedTrucks(TrafficJam jam, Position playerPosition) {
        List<AIDriver> toRemove = new ArrayList<>();
        
        for (AIDriver driver : jam.getSpawnedDrivers()) {
            double distance = driver.getPosition().distanceTo(playerPosition);
            
            // Check if truck is behind player (simplified check)
            if (isBehindPlayer(driver.getPosition(), playerPosition) && distance > DESPAWN_DISTANCE) {
                toRemove.add(driver);
            }
        }
        
        for (AIDriver driver : toRemove) {
            jam.removeSpawnedDriver(driver);
            logger.debug("Despawned traffic truck: {}", driver.getTruckId());
        }
    }

    /**
     * Check if a position is behind the player.
     * Simplified check using X coordinate (assumes forward is positive X).
     * 
     * @param truckPos Truck position
     * @param playerPos Player position
     * @return true if truck is behind player
     */
    private boolean isBehindPlayer(Position truckPos, Position playerPos) {
        return truckPos.getX() < playerPos.getX();
    }

    /**
     * Determine the type of traffic jam.
     * 
     * @return Traffic jam type
     */
    private TrafficJamType determineJamType() {
        // For now, mostly random jams
        // TODO: Consider time of day for rush hour, incidents for accidents
        double rand = Math.random();
        
        if (rand < 0.1) {
            return TrafficJamType.ACCIDENT;
        } else if (rand < 0.2) {
            return TrafficJamType.CONSTRUCTION;
        } else if (rand < 0.3) {
            return TrafficJamType.RUSH_HOUR;
        } else {
            return TrafficJamType.RANDOM;
        }
    }

    /**
     * Calculate duration for a traffic jam based on type.
     * 
     * @param type Traffic jam type
     * @return Duration in milliseconds
     */
    private long calculateDuration(TrafficJamType type) {
        long baseDuration;
        
        switch (type) {
            case ACCIDENT:
                baseDuration = 5 * 60 * 1000; // 5 minutes
                break;
            case CONSTRUCTION:
                baseDuration = 8 * 60 * 1000; // 8 minutes
                break;
            case RUSH_HOUR:
                baseDuration = 7 * 60 * 1000; // 7 minutes
                break;
            case RANDOM:
            default:
                baseDuration = 3 * 60 * 1000; // 3 minutes
                break;
        }
        
        // Add some randomness (±30%)
        long variance = (long) (baseDuration * 0.3 * (Math.random() - 0.5) * 2);
        long duration = baseDuration + variance;
        
        // Clamp to min/max
        return Math.max(MIN_DURATION_MS, Math.min(MAX_DURATION_MS, duration));
    }

    /**
     * Get all active traffic jams.
     * 
     * @return List of active traffic jams
     */
    public List<TrafficJam> getActiveJams() {
        return new ArrayList<>(activeJams);
    }

    /**
     * Get all spawned AI drivers from all active jams.
     * 
     * @return List of AI drivers
     */
    public List<AIDriver> getAllSpawnedDrivers() {
        List<AIDriver> allDrivers = new ArrayList<>();
        for (TrafficJam jam : activeJams) {
            allDrivers.addAll(jam.getSpawnedDrivers());
        }
        return allDrivers;
    }

    /**
     * Check if player is currently in a traffic jam.
     * 
     * @return true if in jam
     */
    public boolean isPlayerInJam() {
        return playerInJam;
    }

    /**
     * Clear all active traffic jams (for cleanup).
     */
    public void clearAllJams() {
        logger.info("Clearing all traffic jams");
        activeJams.clear();
        playerInJam = false;
        congestionDetector.reset();
    }
}
