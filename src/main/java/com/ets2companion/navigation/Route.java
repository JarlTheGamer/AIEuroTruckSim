package com.ets2companion.navigation;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a navigation route with waypoints.
 */
public class Route {
    private List<Waypoint> waypoints;
    private double totalDistance;
    private double estimatedTime;

    public Route() {
        this.waypoints = new ArrayList<>();
        this.totalDistance = 0.0;
        this.estimatedTime = 0.0;
    }

    public Route(List<Waypoint> waypoints, double totalDistance, double estimatedTime) {
        this.waypoints = waypoints != null ? waypoints : new ArrayList<>();
        this.totalDistance = totalDistance;
        this.estimatedTime = estimatedTime;
    }

    public List<Waypoint> getWaypoints() {
        return waypoints;
    }

    public void setWaypoints(List<Waypoint> waypoints) {
        this.waypoints = waypoints;
    }

    public double getTotalDistance() {
        return totalDistance;
    }

    public void setTotalDistance(double totalDistance) {
        this.totalDistance = totalDistance;
    }

    public double getEstimatedTime() {
        return estimatedTime;
    }

    public void setEstimatedTime(double estimatedTime) {
        this.estimatedTime = estimatedTime;
    }

    /**
     * Add a waypoint to the route.
     */
    public void addWaypoint(Waypoint waypoint) {
        this.waypoints.add(waypoint);
        this.totalDistance += waypoint.getDistanceFromPrev();
    }

    /**
     * Check if the route is empty.
     */
    public boolean isEmpty() {
        return waypoints.isEmpty();
    }

    /**
     * Get the number of waypoints in the route.
     */
    public int size() {
        return waypoints.size();
    }

    @Override
    public String toString() {
        return String.format("Route(waypoints=%d, distance=%.2fkm, time=%.2fh)", 
            waypoints.size(), totalDistance / 1000.0, estimatedTime / 3600.0);
    }
}
