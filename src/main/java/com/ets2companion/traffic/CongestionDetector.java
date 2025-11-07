package com.ets2companion.traffic;

import com.ets2companion.telemetry.models.TelemetryData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Detects traffic congestion based on telemetry data.
 * 
 * <p>Congestion is detected when:
 * <ul>
 *   <li>Vehicle is on a highway (speed limit > 80 km/h)</li>
 *   <li>Vehicle speed is below 20 km/h</li>
 *   <li>Condition persists for at least 30 seconds</li>
 * </ul>
 */
public class CongestionDetector {
    
    private static final Logger logger = LoggerFactory.getLogger(CongestionDetector.class);
    
    private static final float HIGHWAY_SPEED_LIMIT_THRESHOLD = 80.0f; // km/h
    private static final float CONGESTION_SPEED_THRESHOLD = 20.0f; // km/h
    private static final long CONGESTION_DURATION_THRESHOLD = 30000; // 30 seconds in milliseconds
    
    private long congestionStartTime = 0;
    private boolean inCongestion = false;

    /**
     * Check if the player is currently in traffic congestion.
     * 
     * @param telemetry Current telemetry data
     * @return true if congestion is detected
     */
    public boolean isInCongestion(TelemetryData telemetry) {
        // Must be on highway (speed limit > 80 km/h)
        if (telemetry.getSpeedLimit() < HIGHWAY_SPEED_LIMIT_THRESHOLD) {
            resetCongestionTimer();
            return false;
        }
        
        // Check if speed is below congestion threshold
        if (telemetry.getSpeed() < CONGESTION_SPEED_THRESHOLD) {
            // Start or continue congestion timer
            if (congestionStartTime == 0) {
                congestionStartTime = System.currentTimeMillis();
                logger.debug("Congestion timer started (speed: {} km/h)", telemetry.getSpeed());
            }
            
            // Check if congestion has persisted long enough
            long congestionDuration = System.currentTimeMillis() - congestionStartTime;
            if (congestionDuration >= CONGESTION_DURATION_THRESHOLD) {
                if (!inCongestion) {
                    logger.info("Congestion detected after {} seconds", congestionDuration / 1000);
                    inCongestion = true;
                }
                return true;
            }
        } else {
            // Speed is above threshold, reset timer
            resetCongestionTimer();
        }
        
        return false;
    }

    /**
     * Estimate the severity of the traffic jam based on speed and speed limit.
     * 
     * @param speed Current vehicle speed (km/h)
     * @param speedLimit Current speed limit (km/h)
     * @return Severity level (1-5)
     */
    public int estimateSeverity(float speed, float speedLimit) {
        // Calculate speed ratio (how slow compared to limit)
        float speedRatio = speed / speedLimit;
        
        // Map speed ratio to severity (1-5)
        if (speedRatio < 0.05f) {
            return 5; // Nearly stopped (< 5% of speed limit)
        } else if (speedRatio < 0.10f) {
            return 4; // Very slow (< 10% of speed limit)
        } else if (speedRatio < 0.15f) {
            return 3; // Slow (< 15% of speed limit)
        } else if (speedRatio < 0.20f) {
            return 2; // Moderate slowdown (< 20% of speed limit)
        } else {
            return 1; // Minor slowdown
        }
    }

    /**
     * Reset the congestion detection state.
     */
    public void reset() {
        resetCongestionTimer();
    }

    /**
     * Check if currently tracking congestion.
     * 
     * @return true if in congestion state
     */
    public boolean isCurrentlyInCongestion() {
        return inCongestion;
    }

    private void resetCongestionTimer() {
        if (congestionStartTime != 0 || inCongestion) {
            logger.debug("Congestion timer reset");
        }
        congestionStartTime = 0;
        inCongestion = false;
    }
}
