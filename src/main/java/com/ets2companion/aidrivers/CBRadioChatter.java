package com.ets2companion.aidrivers;

import com.ets2companion.characters.AIDriver;
import com.ets2companion.dialogue.DialogueGenerator;
import com.ets2companion.telemetry.models.TelemetryData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Manages CB radio chatter from AI drivers.
 * Generates random conversations and contextual dialogue.
 */
public class CBRadioChatter {
    
    private static final Logger logger = LoggerFactory.getLogger(CBRadioChatter.class);
    
    private static final long MIN_CHATTER_INTERVAL_MS = 5 * 60 * 1000; // 5 minutes
    private static final long MAX_CHATTER_INTERVAL_MS = 10 * 60 * 1000; // 10 minutes
    
    private final Random random;
    private long lastChatterTime;
    private long nextChatterTime;
    
    private final List<String> chatterTopics;

    /**
     * Create a new CB radio chatter manager.
     */
    public CBRadioChatter() {
        this.random = new Random();
        this.lastChatterTime = System.currentTimeMillis();
        this.nextChatterTime = calculateNextChatterTime();
        
        // Initialize conversation topics
        this.chatterTopics = Arrays.asList(
            "road conditions",
            "traffic situation",
            "weather",
            "trucking stories",
            "fuel prices",
            "rest stops",
            "delivery schedules",
            "truck maintenance",
            "favorite routes",
            "radio stations"
        );
        
        logger.info("CB radio chatter initialized");
    }

    /**
     * Check if it's time for random chatter and generate if needed.
     * 
     * @param aiDrivers Available AI drivers
     * @param telemetry Current telemetry data
     * @return Optional chatter prompt and driver, or empty if not time yet
     */
    public Optional<ChatterEvent> checkForChatter(Collection<AIDriver> aiDrivers, TelemetryData telemetry) {
        long currentTime = System.currentTimeMillis();
        
        // Check if it's time for chatter
        if (currentTime < nextChatterTime) {
            return Optional.empty();
        }
        
        // Need at least one AI driver
        if (aiDrivers.isEmpty()) {
            nextChatterTime = calculateNextChatterTime();
            return Optional.empty();
        }
        
        // Select random driver
        AIDriver driver = selectRandomDriver(aiDrivers);
        
        // Generate chatter prompt
        String prompt = generateChatterPrompt(driver, telemetry);
        
        // Update timing
        lastChatterTime = currentTime;
        nextChatterTime = calculateNextChatterTime();
        
        logger.debug("Generated CB chatter for driver: {}", driver.getName());
        
        return Optional.of(new ChatterEvent(driver, prompt));
    }

    /**
     * Generate chatter when passing or at rest stops.
     * 
     * @param driver AI driver
     * @param context Context (passing, rest stop, etc.)
     * @param telemetry Current telemetry data
     * @return Chatter prompt
     */
    public String generateContextualChatter(AIDriver driver, String context, TelemetryData telemetry) {
        String topic = chatterTopics.get(random.nextInt(chatterTopics.size()));
        
        return String.format(
            "You are %s, a truck driver on CB radio. Context: %s. " +
            "Make a brief, casual comment about %s. " +
            "Keep it realistic and trucker-like. 1-2 sentences max.",
            driver.getName(), context, topic
        );
    }

    /**
     * Generate a random chatter prompt.
     * 
     * @param driver AI driver
     * @param telemetry Current telemetry data
     * @return Chatter prompt
     */
    private String generateChatterPrompt(AIDriver driver, TelemetryData telemetry) {
        String topic = chatterTopics.get(random.nextInt(chatterTopics.size()));
        String timeOfDay = getTimeOfDay();
        
        return String.format(
            "You are %s, a truck driver on CB radio. Time: %s. " +
            "Make a brief, casual comment about %s. " +
            "Keep it realistic and trucker-like. 1-2 sentences max.",
            driver.getName(), timeOfDay, topic
        );
    }

    /**
     * Select a random driver from the collection.
     * 
     * @param drivers Collection of AI drivers
     * @return Random driver
     */
    private AIDriver selectRandomDriver(Collection<AIDriver> drivers) {
        List<AIDriver> driverList = new ArrayList<>(drivers);
        return driverList.get(random.nextInt(driverList.size()));
    }

    /**
     * Calculate the next time chatter should occur.
     * 
     * @return Next chatter time in milliseconds
     */
    private long calculateNextChatterTime() {
        long interval = ThreadLocalRandom.current().nextLong(
            MIN_CHATTER_INTERVAL_MS, 
            MAX_CHATTER_INTERVAL_MS
        );
        return System.currentTimeMillis() + interval;
    }

    /**
     * Get a simple time of day description.
     * 
     * @return Time of day string
     */
    private String getTimeOfDay() {
        Calendar cal = Calendar.getInstance();
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        
        if (hour >= 5 && hour < 12) {
            return "morning";
        } else if (hour >= 12 && hour < 17) {
            return "afternoon";
        } else if (hour >= 17 && hour < 21) {
            return "evening";
        } else {
            return "night";
        }
    }

    /**
     * Reset chatter timing (useful for testing or when game state changes).
     */
    public void reset() {
        lastChatterTime = System.currentTimeMillis();
        nextChatterTime = calculateNextChatterTime();
    }

    /**
     * Get time until next chatter in milliseconds.
     * 
     * @return Milliseconds until next chatter
     */
    public long getTimeUntilNextChatter() {
        return Math.max(0, nextChatterTime - System.currentTimeMillis());
    }

    /**
     * Event containing chatter information.
     */
    public static class ChatterEvent {
        private final AIDriver driver;
        private final String prompt;

        public ChatterEvent(AIDriver driver, String prompt) {
            this.driver = driver;
            this.prompt = prompt;
        }

        public AIDriver getDriver() {
            return driver;
        }

        public String getPrompt() {
            return prompt;
        }
    }
}
