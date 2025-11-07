package com.ets2companion.telemetry.models;

/**
 * Represents rotation angles (pitch, yaw, roll) in radians.
 */
public class Rotation {
    private float pitch;
    private float yaw;
    private float roll;

    public Rotation() {
    }

    public Rotation(float pitch, float yaw, float roll) {
        this.pitch = pitch;
        this.yaw = yaw;
        this.roll = roll;
    }

    public float getPitch() {
        return pitch;
    }

    public void setPitch(float pitch) {
        this.pitch = pitch;
    }

    public float getYaw() {
        return yaw;
    }

    public void setYaw(float yaw) {
        this.yaw = yaw;
    }

    public float getRoll() {
        return roll;
    }

    public void setRoll(float roll) {
        this.roll = roll;
    }

    @Override
    public String toString() {
        return String.format("Rotation(pitch=%.2f, yaw=%.2f, roll=%.2f)", pitch, yaw, roll);
    }
}
