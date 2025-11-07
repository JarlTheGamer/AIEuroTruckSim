package com.ets2companion.telemetry.models;

/**
 * Represents the complete telemetry data snapshot from ETS2.
 * Contains all relevant game state information for event detection and AI responses.
 */
public class TelemetryData {
    private long timestamp;
    private float speed;           // km/h
    private float speedLimit;      // km/h
    private float damage;          // percentage (0-100)
    private float fuel;            // percentage (0-100)
    private boolean jobActive;
    private String jobDestination;
    private long jobDeadline;      // unix timestamp in milliseconds
    private int jobIncome;         // in-game currency
    private Position position;
    private Rotation rotation;
    private boolean isPaused;
    private float steering;        // -1 to 1
    private float throttle;        // 0 to 1
    private float brake;           // 0 to 1

    public TelemetryData() {
        this.timestamp = System.currentTimeMillis();
        this.position = new Position();
        this.rotation = new Rotation();
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public float getSpeed() {
        return speed;
    }

    public void setSpeed(float speed) {
        this.speed = speed;
    }

    public float getSpeedLimit() {
        return speedLimit;
    }

    public void setSpeedLimit(float speedLimit) {
        this.speedLimit = speedLimit;
    }

    public float getDamage() {
        return damage;
    }

    public void setDamage(float damage) {
        this.damage = damage;
    }

    public float getFuel() {
        return fuel;
    }

    public void setFuel(float fuel) {
        this.fuel = fuel;
    }

    public boolean isJobActive() {
        return jobActive;
    }

    public void setJobActive(boolean jobActive) {
        this.jobActive = jobActive;
    }

    public String getJobDestination() {
        return jobDestination;
    }

    public void setJobDestination(String jobDestination) {
        this.jobDestination = jobDestination;
    }

    public long getJobDeadline() {
        return jobDeadline;
    }

    public void setJobDeadline(long jobDeadline) {
        this.jobDeadline = jobDeadline;
    }

    public int getJobIncome() {
        return jobIncome;
    }

    public void setJobIncome(int jobIncome) {
        this.jobIncome = jobIncome;
    }

    public Position getPosition() {
        return position;
    }

    public void setPosition(Position position) {
        this.position = position;
    }

    public Rotation getRotation() {
        return rotation;
    }

    public void setRotation(Rotation rotation) {
        this.rotation = rotation;
    }

    public boolean isPaused() {
        return isPaused;
    }

    public void setPaused(boolean paused) {
        isPaused = paused;
    }

    public float getSteering() {
        return steering;
    }

    public void setSteering(float steering) {
        this.steering = steering;
    }

    public float getThrottle() {
        return throttle;
    }

    public void setThrottle(float throttle) {
        this.throttle = throttle;
    }

    public float getBrake() {
        return brake;
    }

    public void setBrake(float brake) {
        this.brake = brake;
    }

    /**
     * Create a copy of this telemetry data.
     */
    public TelemetryData copy() {
        TelemetryData copy = new TelemetryData();
        copy.timestamp = this.timestamp;
        copy.speed = this.speed;
        copy.speedLimit = this.speedLimit;
        copy.damage = this.damage;
        copy.fuel = this.fuel;
        copy.jobActive = this.jobActive;
        copy.jobDestination = this.jobDestination;
        copy.jobDeadline = this.jobDeadline;
        copy.jobIncome = this.jobIncome;
        copy.position = new Position(this.position.getX(), this.position.getY(), this.position.getZ());
        copy.rotation = new Rotation(this.rotation.getPitch(), this.rotation.getYaw(), this.rotation.getRoll());
        copy.isPaused = this.isPaused;
        copy.steering = this.steering;
        copy.throttle = this.throttle;
        copy.brake = this.brake;
        return copy;
    }

    @Override
    public String toString() {
        return String.format("TelemetryData(speed=%.1f km/h, damage=%.1f%%, position=%s, jobActive=%s)",
                speed, damage, position, jobActive);
    }
}
