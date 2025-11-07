package com.ets2companion.traffic;

import com.ets2companion.characters.AIDriver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Generates CB radio chatter for traffic jam situations.
 * 
 * <p>Features:
 * <ul>
 *   <li>Generate dialogue from 3-5 different AI drivers in the jam</li>
 *   <li>Stagger dialogue timing (not all at once)</li>
 *   <li>Include varied personalities (patient, frustrated, informative)</li>
 * </ul>
 */
public class TrafficJamChatter {
    
    private static final Logger logger = LoggerFactory.getLogger(TrafficJamChatter.class);
    
    private static final int MIN_CHATTERS = 3;
    private static final int MAX_CHATTERS = 5;
    private static final long CHATTER_STAGGER_MS = 15000; // 15 seconds between chatters
    
    private final Random random;
    private final Map<String, Long> lastChatterTime; // Track when each driver last spoke

    public TrafficJamChatter() {
        this.random = new Random();
        this.lastChatterTime = new HashMap<>();
    }

    /**
     * Generate traffic jam chatter events for multiple drivers.
     * 
     * @param jam Traffic jam event
     * @param elapsedTime Time since jam started (milliseconds)
     * @return List of chatter events with timing
     */
    public List<ChatterEvent> generateJamChatter(TrafficJam jam, long elapsedTime) {
        List<ChatterEvent> events = new ArrayList<>();
        List<AIDriver> drivers = jam.getSpawnedDrivers();
        
        if (drivers.isEmpty()) {
            return events;
        }
        
        // Determine how many drivers should speak
        int chatterCount = MIN_CHATTERS + random.nextInt(MAX_CHATTERS - MIN_CHATTERS + 1);
        chatterCount = Math.min(chatterCount, drivers.size());
        
        // Select random drivers
        List<AIDriver> selectedDrivers = selectRandomDrivers(drivers, chatterCount);
        
        // Generate chatter for each driver with staggered timing
        long baseDelay = 5000; // Start after 5 seconds
        for (int i = 0; i < selectedDrivers.size(); i++) {
            AIDriver driver = selectedDrivers.get(i);
            
            // Check if this driver spoke recently
            if (hasSpokenRecently(driver, elapsedTime)) {
                continue;
            }
            
            String prompt = generateTrafficJamPrompt(driver, jam, elapsedTime);
            long delay = baseDelay + (i * CHATTER_STAGGER_MS);
            
            events.add(new ChatterEvent(driver, prompt, delay));
            lastChatterTime.put(driver.getTruckId(), elapsedTime);
        }
        
        logger.debug("Generated {} traffic jam chatter events", events.size());
        return events;
    }

    /**
     * Generate a prompt for traffic jam dialogue.
     * 
     * @param driver AI driver
     * @param jam Traffic jam
     * @param elapsedTime Time in jam (milliseconds)
     * @return Dialogue prompt
     */
    private String generateTrafficJamPrompt(AIDriver driver, TrafficJam jam, long elapsedTime) {
        int elapsedMinutes = (int) (elapsedTime / 60000);
        String jamType = jam.getType().toString().toLowerCase().replace('_', ' ');
        
        // Select dialogue type based on elapsed time and personality
        String dialogueType = selectDialogueType(driver, elapsedMinutes);
        
        StringBuilder prompt = new StringBuilder();
        prompt.append("You are ").append(driver.getName());
        prompt.append(", a truck driver stuck in traffic on CB radio. ");
        prompt.append("Situation: ").append(jamType).append(" causing delays. ");
        prompt.append("You've been waiting for ").append(elapsedMinutes).append(" minutes. ");
        
        switch (dialogueType) {
            case "initial":
                prompt.append("Make a brief comment about just entering the traffic jam. ");
                break;
            case "frustrated":
                prompt.append("Express frustration about the delay. ");
                break;
            case "patient":
                prompt.append("Make a calm, patient comment about the situation. ");
                break;
            case "informative":
                prompt.append("Share information or observations about the traffic. ");
                break;
            case "clearing":
                prompt.append("Comment that traffic seems to be moving again. ");
                break;
        }
        
        prompt.append("Keep it brief and realistic. 1-2 sentences max.");
        
        return prompt.toString();
    }

    /**
     * Select dialogue type based on driver personality and elapsed time.
     * 
     * @param driver AI driver
     * @param elapsedMinutes Minutes in traffic
     * @return Dialogue type
     */
    private String selectDialogueType(AIDriver driver, int elapsedMinutes) {
        String personality = driver.getPersonality().toLowerCase();
        
        // Initial comments (first 2 minutes)
        if (elapsedMinutes < 2) {
            return "initial";
        }
        
        // Frustrated drivers complain more
        if (personality.contains("frustrated") || personality.contains("impatient")) {
            return random.nextDouble() < 0.7 ? "frustrated" : "informative";
        }
        
        // Patient drivers stay calm
        if (personality.contains("patient") || personality.contains("calm")) {
            return random.nextDouble() < 0.7 ? "patient" : "informative";
        }
        
        // Informative drivers share updates
        if (personality.contains("informative") || personality.contains("professional")) {
            return "informative";
        }
        
        // Default: mix of types
        double rand = random.nextDouble();
        if (rand < 0.3) {
            return "frustrated";
        } else if (rand < 0.6) {
            return "patient";
        } else {
            return "informative";
        }
    }

    /**
     * Check if a driver has spoken recently.
     * 
     * @param driver AI driver
     * @param currentTime Current elapsed time
     * @return true if driver spoke in last 2 minutes
     */
    private boolean hasSpokenRecently(AIDriver driver, long currentTime) {
        Long lastTime = lastChatterTime.get(driver.getTruckId());
        if (lastTime == null) {
            return false;
        }
        return (currentTime - lastTime) < 120000; // 2 minutes
    }

    /**
     * Select random drivers from the list.
     * 
     * @param drivers All available drivers
     * @param count Number to select
     * @return Selected drivers
     */
    private List<AIDriver> selectRandomDrivers(List<AIDriver> drivers, int count) {
        List<AIDriver> shuffled = new ArrayList<>(drivers);
        Collections.shuffle(shuffled, random);
        return shuffled.subList(0, Math.min(count, shuffled.size()));
    }

    /**
     * Clear chatter history (for cleanup).
     */
    public void clear() {
        lastChatterTime.clear();
    }

    /**
     * Event containing chatter information with timing.
     */
    public static class ChatterEvent {
        private final AIDriver driver;
        private final String prompt;
        private final long delayMs;

        public ChatterEvent(AIDriver driver, String prompt, long delayMs) {
            this.driver = driver;
            this.prompt = prompt;
            this.delayMs = delayMs;
        }

        public AIDriver getDriver() {
            return driver;
        }

        public String getPrompt() {
            return prompt;
        }

        public long getDelayMs() {
            return delayMs;
        }
    }
}
