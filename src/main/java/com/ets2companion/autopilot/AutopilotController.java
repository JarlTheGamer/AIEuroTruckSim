package com.ets2companion.autopilot;

import com.ets2companion.navigation.Route;
import com.ets2companion.navigation.Waypoint;
import com.ets2companion.telemetry.models.Position;
import com.ets2companion.telemetry.models.TelemetryData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Autopilot controller that enables the co-driver to control the truck.
 * Uses PID controllers for smooth steering and speed control.
 */
public class AutopilotController {
    private static final Logger logger = LoggerFactory.getLogger(AutopilotController.class);
    
    // PID tuning parameters for steering
    private static final double STEERING_KP = 0.5;
    private static final double STEERING_KI = 0.01;
    private static final double STEERING_KD = 0.1;
    
    // PID tuning parameters for speed
    private static final double SPEED_KP = 0.1;
    private static final double SPEED_KI = 0.02;
    private static final double SPEED_KD = 0.05;
    
    // Control parameters
    private static final double MAX_SPEED = 90.0; // km/h
    private static final double TURN_SPEED_REDUCTION = 0.7; // Reduce speed to 70% in turns
    private static final double SHARP_TURN_THRESHOLD = 45.0; // degrees
    private static final double WAYPOINT_REACHED_DISTANCE = 50.0; // meters
    
    private final PIDController steeringPID;
    private final PIDController speedPID;
    private final TruckController truckController;
    
    private boolean isActive;
    private Route currentRoute;
    private int currentWaypointIndex;
    private long lastPlayerInputTime;
    private static final long PLAYER_INPUT_TIMEOUT = 100; // ms
    
    public AutopilotController() {
        this.steeringPID = new PIDController(STEERING_KP, STEERING_KI, STEERING_KD);
        this.speedPID = new PIDController(SPEED_KP, SPEED_KI, SPEED_KD);
        this.truckController = new TruckController();
        this.isActive = false;
        this.currentRoute = null;
        this.currentWaypointIndex = 0;
        this.lastPlayerInputTime = 0;
    }
    
    /**
     * Enable autopilot with the given route.
     */
    public void enable(Route route) {
        if (route == null || route.isEmpty()) {
            logger.warn("Cannot enable autopilot: route is null or empty");
            return;
        }
        
        this.currentRoute = route;
        this.currentWaypointIndex = 0;
        this.isActive = true;
        
        steeringPID.reset();
        speedPID.reset();
        truckController.activate();
        
        logger.info("Autopilot enabled with route: {}", route);
    }
    
    /**
     * Disable autopilot and return control to player.
     */
    public void disable() {
        if (!isActive) {
            return;
        }
        
        this.isActive = false;
        this.currentRoute = null;
        this.currentWaypointIndex = 0;
        
        truckController.deactivate();
        
        logger.info("Autopilot disabled");
    }
    
    /**
     * Check if autopilot is currently active.
     */
    public boolean isActive() {
        return isActive;
    }
    
    /**
     * Update autopilot control based on current telemetry and route.
     * Should be called every frame/update cycle.
     */
    public void update(TelemetryData telemetry, Route route) {
        if (!isActive || telemetry == null) {
            return;
        }
        
        // Use provided route or current route
        Route activeRoute = (route != null) ? route : this.currentRoute;
        if (activeRoute == null || activeRoute.isEmpty()) {
            logger.warn("No route available for autopilot");
            disable();
            return;
        }
        
        // Check for player input (disable autopilot if player takes control)
        if (detectPlayerInput(telemetry)) {
            logger.info("Player input detected, disabling autopilot");
            disable();
            return;
        }
        
        // Check if we've reached the destination
        if (currentWaypointIndex >= activeRoute.getWaypoints().size()) {
            logger.info("Destination reached, disabling autopilot");
            disable();
            return;
        }
        
        // Get current waypoint
        Waypoint targetWaypoint = activeRoute.getWaypoints().get(currentWaypointIndex);
        Position currentPosition = telemetry.getPosition();
        Position targetPosition = targetWaypoint.getPosition();
        
        // Check if we've reached the current waypoint
        double distanceToWaypoint = currentPosition.distanceTo(targetPosition);
        if (distanceToWaypoint < WAYPOINT_REACHED_DISTANCE) {
            currentWaypointIndex++;
            logger.debug("Waypoint {} reached, moving to next", currentWaypointIndex - 1);
            
            if (currentWaypointIndex >= activeRoute.getWaypoints().size()) {
                logger.info("Final waypoint reached");
                disable();
                return;
            }
            
            targetWaypoint = activeRoute.getWaypoints().get(currentWaypointIndex);
            targetPosition = targetWaypoint.getPosition();
        }
        
        // Calculate steering control
        float steeringInput = calculateSteering(currentPosition, telemetry.getRotation().getYaw(), targetPosition);
        
        // Calculate speed control
        float targetSpeed = calculateTargetSpeed(telemetry, targetPosition, currentPosition);
        float[] throttleBrake = calculateSpeedControl(telemetry.getSpeed(), targetSpeed);
        
        // Apply controls
        truckController.setControls(steeringInput, throttleBrake[0], throttleBrake[1]);
    }
    
    /**
     * Calculate steering input to reach target position.
     */
    private float calculateSteering(Position current, float currentYaw, Position target) {
        // Calculate angle to target
        double dx = target.getX() - current.getX();
        double dz = target.getZ() - current.getZ();
        double targetAngle = Math.toDegrees(Math.atan2(dx, dz));
        
        // Normalize angles to -180 to 180
        double angleError = normalizeAngle(targetAngle - currentYaw);
        
        // Use PID controller for smooth steering
        double steeringOutput = steeringPID.calculate(0, angleError);
        
        // Clamp to -1.0 to 1.0
        return (float) Math.max(-1.0, Math.min(1.0, steeringOutput / 90.0));
    }
    
    /**
     * Calculate target speed based on speed limit, route, and upcoming turns.
     */
    private float calculateTargetSpeed(TelemetryData telemetry, Position target, Position current) {
        // Base target speed is the minimum of speed limit and max autopilot speed
        float speedLimit = telemetry.getSpeedLimit();
        float targetSpeed = Math.min(speedLimit > 0 ? speedLimit : MAX_SPEED, (float) MAX_SPEED);
        
        // Reduce speed for turns
        double dx = target.getX() - current.getX();
        double dz = target.getZ() - current.getZ();
        double targetAngle = Math.toDegrees(Math.atan2(dx, dz));
        double angleError = Math.abs(normalizeAngle(targetAngle - telemetry.getRotation().getYaw()));
        
        if (angleError > SHARP_TURN_THRESHOLD) {
            targetSpeed *= TURN_SPEED_REDUCTION;
        }
        
        return targetSpeed;
    }
    
    /**
     * Calculate throttle and brake inputs to reach target speed.
     * Returns [throttle, brake] array.
     */
    private float[] calculateSpeedControl(float currentSpeed, float targetSpeed) {
        // Use PID controller for speed
        double speedError = targetSpeed - currentSpeed;
        double speedOutput = speedPID.calculate(targetSpeed, currentSpeed);
        
        float throttle = 0.0f;
        float brake = 0.0f;
        
        if (speedError > 0) {
            // Need to accelerate
            throttle = (float) Math.max(0.0, Math.min(1.0, speedOutput));
        } else {
            // Need to decelerate
            brake = (float) Math.max(0.0, Math.min(1.0, -speedOutput));
        }
        
        return new float[]{throttle, brake};
    }
    
    /**
     * Detect if player is providing input (to disable autopilot).
     */
    private boolean detectPlayerInput(TelemetryData telemetry) {
        // Check if player is actively steering, throttling, or braking
        // Allow small deadzone to avoid false positives from controller drift
        final float DEADZONE = 0.05f;
        
        boolean hasInput = Math.abs(telemetry.getSteering()) > DEADZONE ||
                          telemetry.getThrottle() > DEADZONE ||
                          telemetry.getBrake() > DEADZONE;
        
        if (hasInput) {
            long currentTime = System.currentTimeMillis();
            if (currentTime - lastPlayerInputTime > PLAYER_INPUT_TIMEOUT) {
                lastPlayerInputTime = currentTime;
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * Normalize angle to -180 to 180 degrees.
     */
    private double normalizeAngle(double angle) {
        while (angle > 180.0) {
            angle -= 360.0;
        }
        while (angle < -180.0) {
            angle += 360.0;
        }
        return angle;
    }
    
    /**
     * Get the current route being followed.
     */
    public Route getCurrentRoute() {
        return currentRoute;
    }
    
    /**
     * Get the current waypoint index.
     */
    public int getCurrentWaypointIndex() {
        return currentWaypointIndex;
    }
}
