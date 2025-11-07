package com.ets2companion.incidents;

import com.ets2companion.telemetry.models.Position;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Represents a road incident (crash, breakdown, etc.).
 */
public class Incident {
    private String id;
    private Position location;
    private IncidentType type;
    private int severity;  // 1-3 (lanes blocked)
    private long timestamp;
    private boolean causesTrafficJam;
    private List<String> involvedVehicles;
    private boolean announced;  // Has been announced via CB
    private boolean playerPassed;  // Player has passed the scene

    public Incident(Position location, IncidentType type, int severity) {
        this.id = UUID.randomUUID().toString();
        this.location = location;
        this.type = type;
        this.severity = Math.max(1, Math.min(3, severity));  // Clamp to 1-3
        this.timestamp = System.currentTimeMillis();
        this.causesTrafficJam = severity >= 2;  // Moderate and severe cause traffic
        this.involvedVehicles = new ArrayList<>();
        this.announced = false;
        this.playerPassed = false;
    }

    public String getId() {
        return id;
    }

    public Position getLocation() {
        return location;
    }

    public IncidentType getType() {
        return type;
    }

    public int getSeverity() {
        return severity;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public boolean causesTrafficJam() {
        return causesTrafficJam;
    }

    public List<String> getInvolvedVehicles() {
        return involvedVehicles;
    }

    public void addInvolvedVehicle(String vehicleModel) {
        this.involvedVehicles.add(vehicleModel);
    }

    public boolean isAnnounced() {
        return announced;
    }

    public void setAnnounced(boolean announced) {
        this.announced = announced;
    }

    public boolean hasPlayerPassed() {
        return playerPassed;
    }

    public void setPlayerPassed(boolean playerPassed) {
        this.playerPassed = playerPassed;
    }

    @Override
    public String toString() {
        return String.format("Incident(id=%s, type=%s, severity=%d, location=%s, announced=%b, passed=%b)",
                id, type, severity, location, announced, playerPassed);
    }
}
