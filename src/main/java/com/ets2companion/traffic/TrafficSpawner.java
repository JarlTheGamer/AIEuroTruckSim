package com.ets2companion.traffic;

import com.ets2companion.characters.AIDriver;
import com.ets2companion.telemetry.models.Position;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Spawns AI trucks to simulate traffic jams.
 * 
 * <p>Spawning strategy:
 * <ul>
 *   <li>Calculate truck count based on severity (severity * 3, range 3-15)</li>
 *   <li>Position trucks 50-200m ahead of player</li>
 *   <li>Distribute trucks across available lanes</li>
 *   <li>Set truck spacing to 10-30m between vehicles</li>
 *   <li>Set truck speeds to 0-15 km/h (some stopped, some crawling)</li>
 * </ul>
 */
public class TrafficSpawner {
    
    private static final Logger logger = LoggerFactory.getLogger(TrafficSpawner.class);
    
    private static final int MIN_TRUCKS = 3;
    private static final int MAX_TRUCKS = 15;
    private static final int TRUCKS_PER_SEVERITY = 3;
    
    private static final double MIN_SPAWN_DISTANCE = 50.0; // meters
    private static final double MAX_SPAWN_DISTANCE = 200.0; // meters
    private static final double MIN_TRUCK_SPACING = 10.0; // meters
    private static final double MAX_TRUCK_SPACING = 30.0; // meters
    
    private static final int MIN_LANES = 2;
    private static final int MAX_LANES = 3;
    
    private static final String[] VOICE_POOL = {"am_adam", "am_liam", "am_eric"};
    private static final String[] TRUCK_NAMES = {
        "Jake", "Mike", "Tom", "Dave", "Steve", "Bob", "Jim", "Dan", "Rick", "Carl",
        "Frank", "Joe", "Bill", "Sam", "Pete", "Ray", "Ed", "Hank", "Walt", "Roy"
    };
    private static final String[] PERSONALITIES = {
        "patient and calm, experienced trucker",
        "frustrated and impatient, complains about delays",
        "friendly and chatty, makes jokes about the situation",
        "quiet and reserved, rarely speaks",
        "informative, shares traffic updates",
        "grumpy old-timer, seen it all before",
        "young and inexperienced, nervous about delays",
        "professional and courteous"
    };
    
    private final Random random;
    private int nameIndex = 0;

    public TrafficSpawner() {
        this.random = new Random();
    }

    /**
     * Spawn AI trucks for a traffic jam.
     * 
     * @param jamLocation Location of the traffic jam
     * @param severity Severity level (1-5)
     * @param playerPosition Current player position
     * @return List of spawned AI drivers
     */
    public List<AIDriver> spawnTrafficTrucks(Position jamLocation, int severity, Position playerPosition) {
        int truckCount = calculateTruckCount(severity);
        logger.info("Spawning {} trucks for traffic jam (severity: {})", truckCount, severity);
        
        List<AIDriver> spawnedTrucks = new ArrayList<>();
        int laneCount = MIN_LANES + random.nextInt(MAX_LANES - MIN_LANES + 1);
        
        double currentDistance = MIN_SPAWN_DISTANCE;
        
        for (int i = 0; i < truckCount; i++) {
            // Calculate position ahead of player
            Position truckPosition = calculateTruckPosition(jamLocation, currentDistance, laneCount);
            
            // Create AI driver
            AIDriver driver = createTrafficDriver(truckPosition, i);
            spawnedTrucks.add(driver);
            
            // Update distance for next truck
            currentDistance += MIN_TRUCK_SPACING + random.nextDouble() * (MAX_TRUCK_SPACING - MIN_TRUCK_SPACING);
            
            // Don't spawn beyond max distance
            if (currentDistance > MAX_SPAWN_DISTANCE) {
                currentDistance = MIN_SPAWN_DISTANCE;
            }
        }
        
        logger.debug("Spawned {} trucks across {} lanes", spawnedTrucks.size(), laneCount);
        return spawnedTrucks;
    }

    /**
     * Calculate the number of trucks to spawn based on severity.
     * 
     * @param severity Severity level (1-5)
     * @return Number of trucks to spawn
     */
    private int calculateTruckCount(int severity) {
        int count = severity * TRUCKS_PER_SEVERITY;
        return Math.max(MIN_TRUCKS, Math.min(MAX_TRUCKS, count));
    }

    /**
     * Calculate position for a truck in the traffic jam.
     * 
     * @param jamLocation Base location of the jam
     * @param distance Distance ahead of jam location
     * @param laneCount Number of lanes available
     * @return Position for the truck
     */
    private Position calculateTruckPosition(Position jamLocation, double distance, int laneCount) {
        // Select random lane (offset from center)
        int lane = random.nextInt(laneCount);
        double laneOffset = (lane - laneCount / 2.0) * 3.5; // 3.5m lane width
        
        // Calculate position ahead with lane offset
        // Simplified: move along X axis for distance, Y for lane offset
        double x = jamLocation.getX() + distance;
        double y = jamLocation.getY() + laneOffset;
        double z = jamLocation.getZ();
        
        return new Position(x, y, z);
    }

    /**
     * Create an AI driver for traffic jam.
     * 
     * @param position Position of the truck
     * @param index Index of the truck (for unique ID)
     * @return AI driver instance
     */
    private AIDriver createTrafficDriver(Position position, int index) {
        String name = TRUCK_NAMES[nameIndex % TRUCK_NAMES.length];
        nameIndex++;
        
        String truckId = "traffic_truck_" + System.currentTimeMillis() + "_" + index;
        String voice = VOICE_POOL[random.nextInt(VOICE_POOL.length)];
        String personality = PERSONALITIES[random.nextInt(PERSONALITIES.length)];
        
        return new AIDriver(name, truckId, voice, personality, position);
    }

    /**
     * Calculate speed for a truck in traffic (0-15 km/h).
     * 
     * @return Speed in km/h
     */
    public float calculateTrafficSpeed() {
        // Some trucks stopped (0 km/h), others crawling (1-15 km/h)
        if (random.nextDouble() < 0.3) {
            return 0.0f; // 30% chance of being completely stopped
        } else {
            return 1.0f + random.nextFloat() * 14.0f; // 1-15 km/h
        }
    }
}
