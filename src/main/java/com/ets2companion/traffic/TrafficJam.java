package com.ets2companion.traffic;

import com.ets2companion.characters.AIDriver;
import com.ets2companion.telemetry.models.Position;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Represents an active traffic jam event with spawned AI drivers.
 */
public class TrafficJam {
    
    private final String id;
    private final Position location;
    private final TrafficJamType type;
    private final int severity;
    private final long startTime;
    private final long duration;
    private final List<AIDriver> spawnedDrivers;
    private boolean isActive;

    /**
     * Create a new traffic jam event.
     * 
     * @param location Location where the traffic jam occurs
     * @param type Type of traffic jam (accident, construction, etc.)
     * @param severity Severity level (1-5, affects number of trucks spawned)
     * @param duration Duration in milliseconds
     */
    public TrafficJam(Position location, TrafficJamType type, int severity, long duration) {
        this.id = UUID.randomUUID().toString();
        this.location = location;
        this.type = type;
        this.severity = Math.max(1, Math.min(5, severity)); // Clamp to 1-5
        this.startTime = System.currentTimeMillis();
        this.duration = duration;
        this.spawnedDrivers = new ArrayList<>();
        this.isActive = true;
    }

    /**
     * Check if the traffic jam has expired.
     * 
     * @return true if the jam should be cleared
     */
    public boolean hasExpired() {
        return System.currentTimeMillis() - startTime > duration;
    }

    /**
     * Add a spawned AI driver to this traffic jam.
     * 
     * @param driver The AI driver to add
     */
    public void addSpawnedDriver(AIDriver driver) {
        spawnedDrivers.add(driver);
    }

    /**
     * Remove a spawned AI driver from this traffic jam.
     * 
     * @param driver The AI driver to remove
     */
    public void removeSpawnedDriver(AIDriver driver) {
        spawnedDrivers.remove(driver);
    }

    // Getters and setters

    public String getId() {
        return id;
    }

    public Position getLocation() {
        return location;
    }

    public TrafficJamType getType() {
        return type;
    }

    public int getSeverity() {
        return severity;
    }

    public long getStartTime() {
        return startTime;
    }

    public long getDuration() {
        return duration;
    }

    public List<AIDriver> getSpawnedDrivers() {
        return new ArrayList<>(spawnedDrivers);
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        isActive = active;
    }

    /**
     * Get the elapsed time since the traffic jam started.
     * 
     * @return Elapsed time in milliseconds
     */
    public long getElapsedTime() {
        return System.currentTimeMillis() - startTime;
    }

    /**
     * Get the remaining time until the traffic jam clears.
     * 
     * @return Remaining time in milliseconds
     */
    public long getRemainingTime() {
        return Math.max(0, duration - getElapsedTime());
    }

    @Override
    public String toString() {
        return String.format("TrafficJam(id=%s, type=%s, severity=%d, location=%s, active=%b)", 
                id, type, severity, location, isActive);
    }
}
