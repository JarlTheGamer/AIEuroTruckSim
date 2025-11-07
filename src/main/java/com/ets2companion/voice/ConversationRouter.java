package com.ets2companion.voice;

import com.ets2companion.characters.AIDriver;
import com.ets2companion.characters.Character;
import com.ets2companion.characters.CoDriver;
import com.ets2companion.characters.Navigator;
import com.ets2companion.telemetry.models.Position;
import com.ets2companion.telemetry.models.TelemetryData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Routes voice input to the appropriate AI character based on context.
 * Determines which character should respond to player speech.
 */
public class ConversationRouter {
    private static final Logger logger = LoggerFactory.getLogger(ConversationRouter.class);
    
    private static final double NEARBY_DRIVER_RADIUS = 500.0; // meters
    
    private final CoDriver coDriver;
    private final Navigator navigator;
    
    public ConversationRouter(CoDriver coDriver, Navigator navigator) {
        this.coDriver = coDriver;
        this.navigator = navigator;
    }
    
    /**
     * Determine which character should respond to player voice input.
     * Priority: Nearby AI Driver > Navigator (if active) > Co-Driver
     * 
     * @param telemetry Current game telemetry
     * @param nearbyDrivers List of AI drivers in proximity
     * @return The character that should respond, or null if none available
     */
    public Character determineTarget(TelemetryData telemetry, List<AIDriver> nearbyDrivers) {
        if (telemetry == null) {
            logger.warn("No telemetry data available for routing");
            return coDriver; // Default to co-driver
        }
        
        // Priority 1: Route to nearest AI driver if within range
        AIDriver nearestDriver = findNearestDriver(telemetry.getPosition(), nearbyDrivers);
        if (nearestDriver != null) {
            logger.debug("Routing conversation to AI driver: {}", nearestDriver.getName());
            return nearestDriver;
        }
        
        // Priority 2: Route to navigator if navigation is active
        if (navigator != null && navigator.isEnabled() && telemetry.isJobActive()) {
            logger.debug("Routing conversation to navigator (navigation active)");
            return navigator;
        }
        
        // Priority 3: Default to co-driver
        logger.debug("Routing conversation to co-driver (default)");
        return coDriver;
    }
    
    /**
     * Find the nearest AI driver within the proximity radius.
     */
    private AIDriver findNearestDriver(Position playerPosition, List<AIDriver> nearbyDrivers) {
        if (nearbyDrivers == null || nearbyDrivers.isEmpty() || playerPosition == null) {
            return null;
        }
        
        AIDriver nearest = null;
        double minDistance = NEARBY_DRIVER_RADIUS;
        
        for (AIDriver driver : nearbyDrivers) {
            if (driver.getPosition() == null) {
                continue;
            }
            
            double distance = calculateDistance(playerPosition, driver.getPosition());
            
            if (distance < minDistance) {
                minDistance = distance;
                nearest = driver;
            }
        }
        
        if (nearest != null) {
            logger.debug("Found nearest AI driver '{}' at {} meters", 
                nearest.getName(), String.format("%.1f", minDistance));
        }
        
        return nearest;
    }
    
    /**
     * Calculate distance between two positions in meters.
     */
    private double calculateDistance(Position p1, Position p2) {
        double dx = p1.getX() - p2.getX();
        double dy = p1.getY() - p2.getY();
        double dz = p1.getZ() - p2.getZ();
        
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
