package com.ets2companion.navigation;

import com.ets2companion.telemetry.models.Position;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

/**
 * Navigation system that provides route calculation and turn-by-turn guidance.
 */
public class NavigationSystem {
    private static final Logger logger = LoggerFactory.getLogger(NavigationSystem.class);
    
    private static final double INSTRUCTION_DISTANCE = 500.0; // Announce 500m before waypoint
    private static final double OFF_ROUTE_THRESHOLD = 200.0; // 200m off route triggers reroute
    private static final double ARRIVAL_DISTANCE = 100.0; // Within 100m of destination
    
    private final AStarPathfinder pathfinder;
    private Route currentRoute;
    private int currentWaypointIndex;
    private boolean hasAnnouncedCurrent;
    private Position destination;

    public NavigationSystem() {
        this.pathfinder = new AStarPathfinder();
        this.currentRoute = null;
        this.currentWaypointIndex = 0;
        this.hasAnnouncedCurrent = false;
        this.destination = null;
    }

    /**
     * Calculate a route from origin to destination.
     */
    public Route calculateRoute(Position origin, Position destination) {
        if (origin == null || destination == null) {
            logger.warn("Cannot calculate route: origin or destination is null");
            return new Route();
        }

        logger.info("Calculating route from {} to {}", origin, destination);
        
        this.currentRoute = pathfinder.calculateRoute(origin, destination);
        this.currentWaypointIndex = 0;
        this.hasAnnouncedCurrent = false;
        this.destination = destination;
        
        return this.currentRoute;
    }

    /**
     * Get the next navigation instruction based on current position.
     * Returns instruction when player is within announcement distance of waypoint.
     */
    public Optional<String> getNextInstruction(Position position, Route route) {
        if (route == null || route.isEmpty() || position == null) {
            return Optional.empty();
        }

        // Use provided route or current route
        Route activeRoute = (route != null) ? route : this.currentRoute;
        if (activeRoute == null || activeRoute.isEmpty()) {
            return Optional.empty();
        }

        // Check if we've reached the end
        if (currentWaypointIndex >= activeRoute.getWaypoints().size()) {
            return Optional.empty();
        }

        Waypoint nextWaypoint = activeRoute.getWaypoints().get(currentWaypointIndex);
        double distanceToWaypoint = position.distanceTo(nextWaypoint.getPosition());

        // Check if we're approaching the waypoint
        if (distanceToWaypoint <= INSTRUCTION_DISTANCE && !hasAnnouncedCurrent) {
            hasAnnouncedCurrent = true;
            
            String instruction;
            if (currentWaypointIndex == activeRoute.getWaypoints().size() - 1) {
                // Last waypoint - arrival
                instruction = String.format("In %.0f meters, %s", 
                    distanceToWaypoint, nextWaypoint.getInstruction());
            } else {
                // Regular waypoint
                instruction = String.format("In %.0f meters, %s", 
                    distanceToWaypoint, nextWaypoint.getInstruction());
            }
            
            logger.info("Navigation instruction: {}", instruction);
            return Optional.of(instruction);
        }

        // Check if we've passed the waypoint (within 50m)
        if (distanceToWaypoint < 50.0 && hasAnnouncedCurrent) {
            currentWaypointIndex++;
            hasAnnouncedCurrent = false;
            
            // Check if we've reached destination
            if (currentWaypointIndex >= activeRoute.getWaypoints().size()) {
                logger.info("Destination reached");
                return Optional.of("You have arrived at your destination");
            }
        }

        return Optional.empty();
    }

    /**
     * Check if the player is off the calculated route.
     */
    public boolean isOffRoute(Position position, Route route) {
        if (route == null || route.isEmpty() || position == null) {
            return false;
        }

        Route activeRoute = (route != null) ? route : this.currentRoute;
        if (activeRoute == null || activeRoute.isEmpty()) {
            return false;
        }

        // Check distance to current waypoint
        if (currentWaypointIndex < activeRoute.getWaypoints().size()) {
            Waypoint currentWaypoint = activeRoute.getWaypoints().get(currentWaypointIndex);
            double distance = position.distanceTo(currentWaypoint.getPosition());
            
            // If we're too far from the waypoint, we're off route
            if (distance > OFF_ROUTE_THRESHOLD) {
                logger.warn("Player is off route: distance to waypoint = {:.2f}m", distance);
                return true;
            }
        }

        return false;
    }

    /**
     * Generate rerouting instruction when player goes off route.
     */
    public String getRerouteInstruction(Position currentPosition) {
        if (destination == null) {
            return "Recalculating route...";
        }

        // Recalculate route from current position
        calculateRoute(currentPosition, destination);
        
        return "Recalculating route to destination";
    }

    /**
     * Check if player is approaching destination.
     */
    public boolean isApproachingDestination(Position position) {
        if (destination == null || position == null) {
            return false;
        }

        double distance = position.distanceTo(destination);
        return distance <= ARRIVAL_DISTANCE;
    }

    /**
     * Get the current route.
     */
    public Route getCurrentRoute() {
        return currentRoute;
    }

    /**
     * Clear the current route.
     */
    public void clearRoute() {
        this.currentRoute = null;
        this.currentWaypointIndex = 0;
        this.hasAnnouncedCurrent = false;
        this.destination = null;
        logger.info("Route cleared");
    }

    /**
     * Get remaining distance to destination.
     */
    public double getRemainingDistance(Position position) {
        if (currentRoute == null || currentRoute.isEmpty() || position == null) {
            return 0.0;
        }

        double remaining = 0.0;

        // Add distance to current waypoint
        if (currentWaypointIndex < currentRoute.getWaypoints().size()) {
            Waypoint currentWaypoint = currentRoute.getWaypoints().get(currentWaypointIndex);
            remaining += position.distanceTo(currentWaypoint.getPosition());

            // Add distances of remaining waypoints
            for (int i = currentWaypointIndex + 1; i < currentRoute.getWaypoints().size(); i++) {
                remaining += currentRoute.getWaypoints().get(i).getDistanceFromPrev();
            }
        }

        return remaining;
    }

    /**
     * Get estimated time to destination based on current position and average speed.
     */
    public double getEstimatedTimeToDestination(Position position, double averageSpeed) {
        double remainingDistance = getRemainingDistance(position);
        
        if (remainingDistance == 0.0 || averageSpeed == 0.0) {
            return 0.0;
        }

        // Convert to hours
        return (remainingDistance / 1000.0) / averageSpeed * 3600.0; // seconds
    }
}
