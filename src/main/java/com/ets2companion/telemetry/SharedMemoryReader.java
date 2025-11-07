package com.ets2companion.telemetry;

import com.ets2companion.telemetry.models.Position;
import com.ets2companion.telemetry.models.Rotation;
import com.ets2companion.telemetry.models.TelemetryData;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.WinNT;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Reads telemetry data from ETS2 shared memory using JNA.
 * Connects to the "Local\\SCSTelemetry" shared memory region created by the SCS SDK plugin.
 */
public class SharedMemoryReader {
    private static final Logger logger = LoggerFactory.getLogger(SharedMemoryReader.class);
    private static final String SHARED_MEMORY_NAME = "Local\\SCSTelemetry";
    private static final int SHARED_MEMORY_SIZE = 16384; // 16KB buffer
    
    private WinNT.HANDLE fileHandle;
    private Pointer mappedMemory;
    private boolean isConnected;

    public SharedMemoryReader() {
        this.isConnected = false;
    }

    /**
     * Open connection to the shared memory region.
     * @return true if connection successful, false otherwise
     */
    public boolean openSharedMemory() {
        try {
            // Open existing shared memory object
            fileHandle = Kernel32.INSTANCE.OpenFileMapping(
                WinNT.FILE_MAP_READ,
                false,
                SHARED_MEMORY_NAME
            );

            if (fileHandle == null) {
                logger.debug("Shared memory '{}' not found. Is ETS2 running?", SHARED_MEMORY_NAME);
                return false;
            }

            // Map the shared memory into process address space
            mappedMemory = Kernel32.INSTANCE.MapViewOfFile(
                fileHandle,
                WinNT.FILE_MAP_READ,
                0,
                0,
                SHARED_MEMORY_SIZE
            );

            if (mappedMemory == null) {
                logger.error("Failed to map shared memory view");
                closeSharedMemory();
                return false;
            }

            isConnected = true;
            logger.info("Successfully connected to shared memory: {}", SHARED_MEMORY_NAME);
            return true;

        } catch (Exception e) {
            logger.error("Error opening shared memory", e);
            closeSharedMemory();
            return false;
        }
    }

    /**
     * Close the shared memory connection and release resources.
     */
    public void closeSharedMemory() {
        try {
            if (mappedMemory != null) {
                Kernel32.INSTANCE.UnmapViewOfFile(mappedMemory);
                mappedMemory = null;
            }

            if (fileHandle != null) {
                Kernel32.INSTANCE.CloseHandle(fileHandle);
                fileHandle = null;
            }

            isConnected = false;
            logger.info("Shared memory connection closed");

        } catch (Exception e) {
            logger.error("Error closing shared memory", e);
        }
    }

    /**
     * Read telemetry data from shared memory.
     * @return TelemetryData object with current game state, or null if read fails
     */
    public TelemetryData readTelemetry() {
        if (!isConnected || mappedMemory == null) {
            return null;
        }

        try {
            // Read raw bytes from shared memory
            byte[] buffer = mappedMemory.getByteArray(0, SHARED_MEMORY_SIZE);
            ByteBuffer byteBuffer = ByteBuffer.wrap(buffer);
            byteBuffer.order(ByteOrder.LITTLE_ENDIAN);

            // Parse the telemetry structure
            TelemetryData data = parseTelemetryData(byteBuffer);
            return data;

        } catch (Exception e) {
            logger.error("Error reading telemetry data", e);
            return null;
        }
    }

    /**
     * Parse binary telemetry data structure into TelemetryData object.
     * This follows the SCS SDK telemetry structure format.
     */
    private TelemetryData parseTelemetryData(ByteBuffer buffer) {
        TelemetryData data = new TelemetryData();

        try {
            // SDK version and game state (first 32 bytes)
            int sdkActive = buffer.getInt(0);
            int paused = buffer.getInt(4);
            
            // Check if SDK is active
            if (sdkActive == 0) {
                return null;
            }

            data.setPaused(paused != 0);

            // Position (offset 64, 3 doubles = 24 bytes)
            double posX = buffer.getDouble(64);
            double posY = buffer.getDouble(72);
            double posZ = buffer.getDouble(80);
            data.setPosition(new Position(posX, posY, posZ));

            // Rotation (offset 88, 3 floats = 12 bytes)
            float pitch = buffer.getFloat(88);
            float yaw = buffer.getFloat(92);
            float roll = buffer.getFloat(96);
            data.setRotation(new Rotation(pitch, yaw, roll));

            // Speed (offset 112, float, in m/s, convert to km/h)
            float speedMs = buffer.getFloat(112);
            data.setSpeed(speedMs * 3.6f);

            // Speed limit (offset 116, float, in m/s, convert to km/h)
            float speedLimitMs = buffer.getFloat(116);
            data.setSpeedLimit(speedLimitMs * 3.6f);

            // Damage (offset 200, float, 0.0 to 1.0, convert to percentage)
            float damageRatio = buffer.getFloat(200);
            data.setDamage(damageRatio * 100.0f);

            // Fuel (offset 204, float, 0.0 to 1.0, convert to percentage)
            float fuelRatio = buffer.getFloat(204);
            data.setFuel(fuelRatio * 100.0f);

            // Controls (offset 300)
            data.setSteering(buffer.getFloat(300));
            data.setThrottle(buffer.getFloat(304));
            data.setBrake(buffer.getFloat(308));

            // Job information (offset 400)
            int jobActive = buffer.getInt(400);
            data.setJobActive(jobActive != 0);

            if (jobActive != 0) {
                // Job destination (offset 404, 64 bytes string)
                byte[] destBytes = new byte[64];
                buffer.position(404);
                buffer.get(destBytes);
                String destination = new String(destBytes).trim().split("\0")[0];
                data.setJobDestination(destination);

                // Job deadline (offset 468, long timestamp)
                long deadline = buffer.getLong(468);
                data.setJobDeadline(deadline);

                // Job income (offset 476, int)
                int income = buffer.getInt(476);
                data.setJobIncome(income);
            }

            data.setTimestamp(System.currentTimeMillis());
            return data;

        } catch (Exception e) {
            logger.error("Error parsing telemetry data", e);
            return null;
        }
    }

    /**
     * Check if connected to shared memory.
     */
    public boolean isConnected() {
        return isConnected;
    }
}
