package com.ets2companion.navigation;

import com.ets2companion.telemetry.models.Position;

/**
 * Represents a single waypoint in a navigation route.
 */
public class Waypoint {
    private Position position;
    private String instruction;
    private double distanceFromPrev;

    public Waypoint() {
    }

    public Waypoint(Position position, String instruction, double distanceFromPrev) {
        this.position = position;
        this.instruction = instruction;
        this.distanceFromPrev = distanceFromPrev;
    }

    public Position getPosition() {
        return position;
    }

    public void setPosition(Position position) {
        this.position = position;
    }

    public String getInstruction() {
        return instruction;
    }

    public void setInstruction(String instruction) {
        this.instruction = instruction;
    }

    public double getDistanceFromPrev() {
        return distanceFromPrev;
    }

    public void setDistanceFromPrev(double distanceFromPrev) {
        this.distanceFromPrev = distanceFromPrev;
    }

    @Override
    public String toString() {
        return String.format("Waypoint(instruction='%s', distance=%.2fm)", instruction, distanceFromPrev);
    }
}
