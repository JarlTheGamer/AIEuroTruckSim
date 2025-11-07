package com.ets2companion.aidrivers;

import com.ets2companion.characters.AIDriver;
import com.ets2companion.telemetry.models.Position;
import com.ets2companion.telemetry.models.TelemetryData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages AI truck drivers on the road.
 * Handles spawning, despawning, and tracking of AI drivers based on player position.
 */
public class AIDriverManager {
    
    private static final Logger logger = LoggerFactory.getLogger(AIDriverManager.class);
    
    private static final double SPAWN_RADIUS_METERS = 5000.0; // 5 km
    private static final double DESPAWN_RADIUS_METERS = 10000.0; // 10 km
    private static final double PROXIMITY_RADIUS_METERS = 500.0; // 500 m
    private static final int MIN_DRIVERS = 2;
    private static final int MAX_DRIVERS = 3;
    
    private final Map<String, AIDriver> activeDrivers;
    private final ProximityDetector proximityDetector;
    private final Random random;
    private final List<String> voicePool;
    private final List<String> namePool;
    private final List<String> personalityPool;
    
    private int driverIdCounter = 0;

    /**
     * Create a new AI Driver Manager.
     * 
     * @param voicePool List of available voice profiles for AI drivers
     */
    public AIDriverManager(List<String> voicePool) {
        this.activeDrivers = new ConcurrentHashMap<>();
        this.proximityDetector = new ProximityDetector();
        this.random = new Random();
        this.voicePool = new ArrayList<>(voicePool);
        
        // Initialize name pool
        this.namePool = Arrays.asList(
            "Jake", "Mike", "Tom", "Dave", "Steve", "Rick", "Joe", "Dan",
            "Frank", "Bill", "Sam", "Jim", "Bob", "Ray", "Carl", "Ed"
        );
        
        // Initialize personality pool
        this.personalityPool = Arrays.asList(
            "friendly and talkative, enjoys sharing road stories",
            "quiet and professional, focused on the job",
            "humorous and sarcastic, makes jokes about trucking life",
            "experienced veteran, gives advice to other drivers",
            "young and enthusiastic, excited about the open road",
            "grumpy but good-hearted, complains about traffic",
            "laid-back and easygoing, takes things as they come",
            "safety-conscious, always warns about road hazards"
        );
        
        logger.info("AIDriverManager initialized with voice pool: {}", voicePool);
    }

    /**
     * Update AI driver positions and manage spawning/despawning.
     * 
     * @param telemetry Current telemetry data
     */
    public void update(TelemetryData telemetry) {
        Position playerPosition = telemetry.getPosition();
        
        // Despawn drivers that are too far away
        despawnDistantDrivers(playerPosition);
        
        // Spawn new drivers if below minimum count
        if (activeDrivers.size() < MIN_DRIVERS) {
            int toSpawn = MIN_DRIVERS - activeDrivers.size();
            spawnDrivers(playerPosition, toSpawn);
        }
    }

    /**
     * Spawn AI drivers near the player position.
     * 
     * @param playerPosition Player's current position
     * @param count Number of drivers to spawn
     */
    public void spawnDrivers(Position playerPosition, int count) {
        if (activeDrivers.size() >= MAX_DRIVERS) {
            logger.debug("Maximum AI drivers reached, not spawning more");
            return;
        }
        
        int actualCount = Math.min(count, MAX_DRIVERS - activeDrivers.size());
        
        for (int i = 0; i < actualCount; i++) {
            AIDriver driver = createRandomDriver(playerPosition);
            activeDrivers.put(driver.getTruckId(), driver);
            logger.info("Spawned AI driver: {}", driver);
        }
    }

    /**
     * Create a random AI driver with unique attributes.
     * 
     * @param playerPosition Player position to spawn near
     * @return New AI driver instance
     */
    private AIDriver createRandomDriver(Position playerPosition) {
        String truckId = "AI_TRUCK_" + (++driverIdCounter);
        String name = namePool.get(random.nextInt(namePool.size()));
        String voice = voicePool.get(random.nextInt(voicePool.size()));
        String personality = personalityPool.get(random.nextInt(personalityPool.size()));
        
        // Spawn within 5km radius, randomly ahead or behind
        Position spawnPosition = generateSpawnPosition(playerPosition);
        
        return new AIDriver(name, truckId, voice, personality, spawnPosition);
    }

    /**
     * Generate a spawn position within the spawn radius.
     * 
     * @param playerPosition Player's current position
     * @return Random position within spawn radius
     */
    private Position generateSpawnPosition(Position playerPosition) {
        // Generate random distance and angle
        double distance = 1000 + random.nextDouble() * (SPAWN_RADIUS_METERS - 1000);
        double angle = random.nextDouble() * 2 * Math.PI;
        
        // Calculate offset
        double offsetX = distance * Math.cos(angle);
        double offsetZ = distance * Math.sin(angle);
        
        return new Position(
            playerPosition.getX() + offsetX,
            playerPosition.getY(),
            playerPosition.getZ() + offsetZ
        );
    }

    /**
     * Despawn drivers that are too far from the player.
     * 
     * @param playerPosition Player's current position
     */
    private void despawnDistantDrivers(Position playerPosition) {
        List<String> toRemove = new ArrayList<>();
        
        for (AIDriver driver : activeDrivers.values()) {
            double distance = driver.distanceToPlayer(playerPosition);
            if (distance > DESPAWN_RADIUS_METERS) {
                toRemove.add(driver.getTruckId());
                logger.info("Despawning AI driver {} (distance: {:.0f}m)", 
                    driver.getName(), distance);
            }
        }
        
        toRemove.forEach(activeDrivers::remove);
    }

    /**
     * Get AI drivers within proximity radius of the player.
     * 
     * @param playerPosition Player's current position
     * @param radius Proximity radius in meters
     * @return List of nearby AI drivers
     */
    public List<AIDriver> getNearbyDrivers(Position playerPosition, double radius) {
        List<AIDriver> nearby = new ArrayList<>();
        
        for (AIDriver driver : activeDrivers.values()) {
            double distance = driver.distanceToPlayer(playerPosition);
            if (distance <= radius) {
                nearby.add(driver);
            }
        }
        
        return nearby;
    }

    /**
     * Get AI drivers within default proximity radius.
     * 
     * @param playerPosition Player's current position
     * @return List of nearby AI drivers
     */
    public List<AIDriver> getNearbyDrivers(Position playerPosition) {
        return getNearbyDrivers(playerPosition, PROXIMITY_RADIUS_METERS);
    }

    /**
     * Get all active AI drivers.
     * 
     * @return Collection of all active drivers
     */
    public Collection<AIDriver> getActiveDrivers() {
        return Collections.unmodifiableCollection(activeDrivers.values());
    }

    /**
     * Get an AI driver by truck ID.
     * 
     * @param truckId Truck identifier
     * @return AI driver or null if not found
     */
    public AIDriver getDriver(String truckId) {
        return activeDrivers.get(truckId);
    }

    /**
     * Get the proximity detector instance.
     * 
     * @return Proximity detector
     */
    public ProximityDetector getProximityDetector() {
        return proximityDetector;
    }

    /**
     * Get the number of active AI drivers.
     * 
     * @return Active driver count
     */
    public int getActiveDriverCount() {
        return activeDrivers.size();
    }

    /**
     * Clear all active AI drivers.
     */
    public void clearAll() {
        logger.info("Clearing all AI drivers");
        activeDrivers.clear();
        driverIdCounter = 0;
    }
}
