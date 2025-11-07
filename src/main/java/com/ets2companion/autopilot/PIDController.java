package com.ets2companion.autopilot;

/**
 * PID (Proportional-Integral-Derivative) controller for smooth control of steering and speed.
 * Implements the standard PID algorithm to minimize error between setpoint and current value.
 */
public class PIDController {
    private final double kp;  // Proportional gain
    private final double ki;  // Integral gain
    private final double kd;  // Derivative gain
    
    private double integral;
    private double previousError;
    private long lastUpdateTime;
    
    /**
     * Creates a new PID controller with specified gains.
     * 
     * @param kp Proportional gain - responds to current error
     * @param ki Integral gain - responds to accumulated error over time
     * @param kd Derivative gain - responds to rate of change of error
     */
    public PIDController(double kp, double ki, double kd) {
        this.kp = kp;
        this.ki = ki;
        this.kd = kd;
        this.integral = 0.0;
        this.previousError = 0.0;
        this.lastUpdateTime = System.currentTimeMillis();
    }
    
    /**
     * Calculates the control output based on the error between setpoint and current value.
     * 
     * @param setpoint The desired target value
     * @param current The current measured value
     * @return The control output to apply
     */
    public double calculate(double setpoint, double current) {
        long currentTime = System.currentTimeMillis();
        double dt = (currentTime - lastUpdateTime) / 1000.0;  // Convert to seconds
        
        if (dt <= 0) {
            dt = 0.01;  // Minimum time step to avoid division by zero
        }
        
        double error = setpoint - current;
        
        // Proportional term
        double proportional = kp * error;
        
        // Integral term (accumulated error over time)
        integral += error * dt;
        double integralTerm = ki * integral;
        
        // Derivative term (rate of change of error)
        double derivative = (error - previousError) / dt;
        double derivativeTerm = kd * derivative;
        
        // Calculate total output
        double output = proportional + integralTerm + derivativeTerm;
        
        // Update state for next iteration
        previousError = error;
        lastUpdateTime = currentTime;
        
        return output;
    }
    
    /**
     * Resets the controller state (integral and previous error).
     * Call this when the controller is disabled or when starting a new control session.
     */
    public void reset() {
        integral = 0.0;
        previousError = 0.0;
        lastUpdateTime = System.currentTimeMillis();
    }
    
    /**
     * Clamps the integral term to prevent windup.
     * Useful when the output is saturated and the integral keeps growing.
     * 
     * @param min Minimum integral value
     * @param max Maximum integral value
     */
    public void clampIntegral(double min, double max) {
        if (integral < min) {
            integral = min;
        } else if (integral > max) {
            integral = max;
        }
    }
}
