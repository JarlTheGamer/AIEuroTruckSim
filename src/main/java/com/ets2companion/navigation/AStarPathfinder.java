package com.ets2companion.navigation;

import com.ets2companion.telemetry.models.Position;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * A* pathfinding implementation for route calculation.
 * Currently uses simplified straight-line paths.
 * Can be extended with actual road network data.
 */
public class AStarPathfinder {
    private static final Logger logger = LoggerFactory.getLogger(AStarPathfinder.class);
    private static final double WAYPOINT_INTERVAL = 5000.0; // 5km intervals for waypoints

    /**
     * Calculate a route from origin to destination.
     * Currently generates a simplified straight-line route with waypoints.
     * 
     * @param origin Starting position
     * @param destination Target position
     * @return Route with waypoints
     */
    public Route calculateRoute(Position origin, Position destination) {
        if (origin == null || destination == null) {
            logger.warn("Cannot calculate route: origin or destination is null");
            return new Route();
        }

        double totalDistance = origin.distanceTo(destination);
        logger.info("Calculating route: distance = {:.2f}km", totalDistance / 1000.0);

        List<Waypoint> waypoints = generateWaypoints(origin, destination, totalDistance);
        
        // Estimate time based on average speed of 80 km/h
        double estimatedTime = (totalDistance / 1000.0) / 80.0 * 3600.0; // seconds

        Route route = new Route(waypoints, totalDistance, estimatedTime);
        logger.info("Route calculated: {}", route);
        
        return route;
    }

    /**
     * Generate waypoints along the route.
     * Creates intermediate waypoints at regular intervals.
     */
    private List<Waypoint> generateWaypoints(Position origin, Position destination, double totalDistance) {
        List<Waypoint> waypoints = new ArrayList<>();

        // Calculate direction vector
        double dx = destination.getX() - origin.getX();
        double dy = destination.getY() - origin.getY();
        double dz = destination.getZ() - origin.getZ();

        // Normalize direction
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length == 0) {
            // Origin and destination are the same
            waypoints.add(new Waypoint(destination, "You have arrived at your destination", 0.0));
            return waypoints;
        }

        dx /= length;
        dy /= length;
        dz /= length;

        // Generate waypoints at intervals
        int numWaypoints = (int) Math.ceil(totalDistance / WAYPOINT_INTERVAL);
        
        for (int i = 1; i <= numWaypoints; i++) {
            double distance = Math.min(i * WAYPOINT_INTERVAL, totalDistance);
            
            Position waypointPos = new Position(
                origin.getX() + dx * distance,
                origin.getY() + dy * distance,
                origin.getZ() + dz * distance
            );

            String instruction;
            double distanceFromPrev = (i == 1) ? distance : WAYPOINT_INTERVAL;

            if (i == numWaypoints) {
                // Last waypoint - destination
                instruction = "Continue to your destination";
                distanceFromPrev = totalDistance - (i - 1) * WAYPOINT_INTERVAL;
            } else {
                // Intermediate waypoint
                instruction = String.format("Continue straight for %.1f kilometers", 
                    WAYPOINT_INTERVAL / 1000.0);
            }

            waypoints.add(new Waypoint(waypointPos, instruction, distanceFromPrev));
        }

        // Add final arrival waypoint
        waypoints.add(new Waypoint(
            destination, 
            "You have arrived at your destination", 
            0.0
        ));

        return waypoints;
    }

    /**
     * Calculate heuristic distance (straight-line) between two positions.
     * Used for A* algorithm when road network is available.
     */
    private double heuristic(Position a, Position b) {
        return a.distanceTo(b);
    }
}
