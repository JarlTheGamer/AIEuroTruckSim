package com.ets2companion.telemetry;

import com.ets2companion.telemetry.models.TelemetryData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;

/**
 * Monitors ETS2 telemetry data by polling shared memory at 10Hz.
 * Maintains current and previous telemetry state for event detection.
 * Handles automatic reconnection when game starts/stops.
 */
public class TelemetryMonitor {
    private static final Logger logger = LoggerFactory.getLogger(TelemetryMonitor.class);
    private static final int POLL_INTERVAL_MS = 100; // 10Hz = 100ms
    private static final int RECONNECT_INTERVAL_MS = 5000; // 5 seconds
    
    private final SharedMemoryReader memoryReader;
    private final ScheduledExecutorService scheduler;
    private final AtomicBoolean running;
    private final AtomicBoolean gameRunning;
    
    private TelemetryData currentTelemetry;
    private TelemetryData previousTelemetry;
    private BiConsumer<TelemetryData, TelemetryData> telemetryCallback;

    public TelemetryMonitor() {
        this.memoryReader = new SharedMemoryReader();
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "TelemetryMonitor");
            thread.setDaemon(true);
            return thread;
        });
        this.running = new AtomicBoolean(false);
        this.gameRunning = new AtomicBoolean(false);
    }

    /**
     * Set callback to be invoked when telemetry data is updated.
     * Callback receives (previousTelemetry, currentTelemetry).
     */
    public void setTelemetryCallback(BiConsumer<TelemetryData, TelemetryData> callback) {
        this.telemetryCallback = callback;
    }

    /**
     * Start monitoring telemetry data.
     * Attempts to connect to shared memory and begins polling loop.
     */
    public void connect() {
        if (running.get()) {
            logger.warn("TelemetryMonitor is already running");
            return;
        }

        running.set(true);
        logger.info("Starting TelemetryMonitor...");

        // Try initial connection
        if (attemptConnection()) {
            startPolling();
        } else {
            // Schedule reconnection attempts
            startReconnectionLoop();
        }
    }

    /**
     * Attempt to connect to shared memory.
     */
    private boolean attemptConnection() {
        if (memoryReader.openSharedMemory()) {
            gameRunning.set(true);
            logger.info("Connected to ETS2 telemetry");
            return true;
        }
        return false;
    }

    /**
     * Start the main polling loop at 10Hz.
     */
    private void startPolling() {
        scheduler.scheduleAtFixedRate(() -> {
            try {
                poll();
            } catch (Exception e) {
                logger.error("Error in polling loop", e);
            }
        }, 0, POLL_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    /**
     * Start reconnection loop when game is not running.
     */
    private void startReconnectionLoop() {
        logger.info("ETS2 not detected. Waiting for game to start...");
        
        scheduler.scheduleAtFixedRate(() -> {
            try {
                if (!gameRunning.get() && running.get()) {
                    if (attemptConnection()) {
                        logger.info("Successfully reconnected to ETS2");
                        // Polling will continue automatically
                    }
                }
            } catch (Exception e) {
                logger.error("Error in reconnection loop", e);
            }
        }, RECONNECT_INTERVAL_MS, RECONNECT_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    /**
     * Poll telemetry data once.
     * Reads current data, compares with previous, and invokes callback if data changed.
     */
    public void poll() {
        if (!running.get()) {
            return;
        }

        // Try to read telemetry
        TelemetryData newData = memoryReader.readTelemetry();

        if (newData == null) {
            // Connection lost or no data available
            if (gameRunning.get()) {
                logger.info("Lost connection to ETS2 telemetry");
                gameRunning.set(false);
                memoryReader.closeSharedMemory();
                currentTelemetry = null;
                previousTelemetry = null;
            }
            return;
        }

        // Update telemetry state
        previousTelemetry = currentTelemetry;
        currentTelemetry = newData;

        // Invoke callback if registered and we have both current and previous data
        if (telemetryCallback != null && previousTelemetry != null) {
            try {
                telemetryCallback.accept(previousTelemetry, currentTelemetry);
            } catch (Exception e) {
                logger.error("Error in telemetry callback", e);
            }
        }
    }

    /**
     * Get the current telemetry data.
     * @return current telemetry snapshot, or null if not available
     */
    public TelemetryData getCurrentTelemetry() {
        return currentTelemetry;
    }

    /**
     * Get the previous telemetry data.
     * @return previous telemetry snapshot, or null if not available
     */
    public TelemetryData getPreviousTelemetry() {
        return previousTelemetry;
    }

    /**
     * Check if the game is currently running and connected.
     */
    public boolean isGameRunning() {
        return gameRunning.get();
    }

    /**
     * Check if the monitor is running.
     */
    public boolean isRunning() {
        return running.get();
    }

    /**
     * Stop monitoring and disconnect from shared memory.
     */
    public void disconnect() {
        if (!running.get()) {
            return;
        }

        logger.info("Stopping TelemetryMonitor...");
        running.set(false);
        gameRunning.set(false);

        // Shutdown scheduler
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(2, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }

        // Close shared memory connection
        memoryReader.closeSharedMemory();
        
        currentTelemetry = null;
        previousTelemetry = null;

        logger.info("TelemetryMonitor stopped");
    }
}
