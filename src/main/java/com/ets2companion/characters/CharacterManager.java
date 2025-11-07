package com.ets2companion.characters;

import com.ets2companion.config.Config;
import com.ets2companion.dialogue.DialogueService;
import com.ets2companion.events.EventType;
import com.ets2companion.events.GameEvent;
import com.ets2companion.telemetry.models.TelemetryData;
import com.ets2companion.tts.TTSService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Manages all AI characters and orchestrates their responses to game events.
 * Implements priority system and prevents overlapping dialogue.
 */
public class CharacterManager {
    
    private static final Logger logger = LoggerFactory.getLogger(CharacterManager.class);
    
    private final Dispatcher dispatcher;
    private final CoDriver coDriver;
    private final Navigator navigator;
    private final List<AIDriver> aiDrivers;
    
    private final DialogueService dialogueService;
    private final TTSService ttsService;
    private final ExecutorService executorService;
    
    private volatile boolean isProcessing;

    /**
     * Create a new CharacterManager.
     * 
     * @param config Configuration containing character settings
     * @param dialogueService Service for generating dialogue
     * @param ttsService Service for text-to-speech conversion
     */
    public CharacterManager(Config config, DialogueService dialogueService, TTSService ttsService) {
        this.dialogueService = dialogueService;
        this.ttsService = ttsService;
        this.executorService = Executors.newSingleThreadExecutor();
        this.aiDrivers = new ArrayList<>();
        this.isProcessing = false;
        
        // Initialize characters from config
        this.dispatcher = createDispatcher(config);
        this.coDriver = createCoDriver(config);
        this.navigator = createNavigator(config);
        
        logger.info("CharacterManager initialized with dispatcher={}, coDriver={}, navigator={}", 
                    dispatcher.isEnabled(), coDriver.isEnabled(), navigator.isEnabled());
    }

    /**
     * Handle a game event by routing it to appropriate characters.
     * 
     * @param event The game event
     * @param context Current telemetry data
     */
    public void handleEvent(GameEvent event, TelemetryData context) {
        if (isProcessing) {
            logger.debug("Already processing an event, skipping: {}", event.getType());
            return;
        }
        
        // Find the highest priority character that should respond
        Character respondingCharacter = selectRespondingCharacter(event);
        
        if (respondingCharacter == null) {
            logger.debug("No character should respond to event: {}", event.getType());
            return;
        }
        
        if (!respondingCharacter.canSpeak()) {
            logger.debug("Character {} is on cooldown", respondingCharacter.getName());
            return;
        }
        
        // Process the response asynchronously
        executorService.submit(() -> processCharacterResponse(respondingCharacter, event, context));
    }

    /**
     * Select the character that should respond based on priority.
     * Priority: Navigator > Dispatcher > CoDriver > AIDriver
     * 
     * @param event The game event
     * @return The character that should respond, or null if none
     */
    private Character selectRespondingCharacter(GameEvent event) {
        // Priority 1: Navigator (critical navigation instructions)
        if (navigator.isEnabled() && navigator.shouldRespond(event)) {
            return navigator;
        }
        
        // Priority 2: Dispatcher (job-related events)
        if (dispatcher.isEnabled() && dispatcher.shouldRespond(event)) {
            return dispatcher;
        }
        
        // Priority 3: CoDriver (driving events and casual chat)
        if (coDriver.isEnabled() && coDriver.shouldRespond(event)) {
            return coDriver;
        }
        
        // Priority 4: AI Drivers (CB radio chatter)
        for (AIDriver aiDriver : aiDrivers) {
            if (aiDriver.isEnabled() && aiDriver.shouldRespond(event)) {
                return aiDriver;
            }
        }
        
        return null;
    }

    /**
     * Process a character's response to an event.
     * 
     * @param character The responding character
     * @param event The game event
     * @param context Current telemetry data
     */
    private void processCharacterResponse(Character character, GameEvent event, TelemetryData context) {
        try {
            isProcessing = true;
            
            logger.info("Processing response from {} for event {}", character.getName(), event.getType());
            
            // For player speech input, add to conversation history
            if (event.getType() == EventType.PLAYER_SPEECH_INPUT) {
                String playerText = (String) event.getContext().get("text");
                if (playerText != null) {
                    character.addToConversationHistory("Player: " + playerText);
                }
            }
            
            // Generate prompt
            String prompt = character.getPrompt(event, context);
            if (prompt == null || prompt.isEmpty()) {
                logger.warn("Empty prompt generated for character {}", character.getName());
                return;
            }
            
            // Generate dialogue
            String dialogue = dialogueService.generateDialogue(prompt, character);
            if (dialogue == null || dialogue.isEmpty()) {
                logger.warn("Empty dialogue generated for character {}", character.getName());
                return;
            }
            
            logger.info("{} says: {}", character.getName(), dialogue);
            
            // Add character response to conversation history
            character.addToConversationHistory(character.getName() + ": " + dialogue);
            
            // Convert to speech and play
            ttsService.speak(dialogue, character.getVoiceProfile());
            
            // Mark that character has spoken
            character.markSpoke();
            
        } catch (Exception e) {
            logger.error("Error processing character response", e);
        } finally {
            isProcessing = false;
        }
    }

    /**
     * Check if a character can speak (not on cooldown).
     * 
     * @param character The character to check
     * @return true if the character can speak
     */
    public boolean canSpeak(Character character) {
        return character != null && character.canSpeak();
    }

    /**
     * Add an AI driver to the manager.
     * 
     * @param aiDriver The AI driver to add
     */
    public void addAIDriver(AIDriver aiDriver) {
        aiDrivers.add(aiDriver);
        logger.info("Added AI driver: {}", aiDriver.getName());
    }

    /**
     * Remove an AI driver from the manager.
     * 
     * @param aiDriver The AI driver to remove
     */
    public void removeAIDriver(AIDriver aiDriver) {
        aiDrivers.remove(aiDriver);
        logger.info("Removed AI driver: {}", aiDriver.getName());
    }

    /**
     * Get all active AI drivers.
     * 
     * @return List of AI drivers
     */
    public List<AIDriver> getAIDrivers() {
        return new ArrayList<>(aiDrivers);
    }

    /**
     * Shutdown the character manager and clean up resources.
     */
    public void shutdown() {
        logger.info("Shutting down CharacterManager");
        executorService.shutdown();
    }

    // Character factory methods

    private Dispatcher createDispatcher(Config config) {
        Config.CharacterConfig dispatcherConfig = config.getDispatcher();
        if (dispatcherConfig == null) {
            return new Dispatcher("Dispatcher", "af_sky", 
                    "gruff, professional, occasionally sarcastic", false);
        }
        
        return new Dispatcher(
                "Dispatcher",
                dispatcherConfig.getVoice() != null ? dispatcherConfig.getVoice() : "af_sky",
                dispatcherConfig.getPersonality() != null ? dispatcherConfig.getPersonality() : 
                        "gruff, professional, occasionally sarcastic",
                dispatcherConfig.isEnabled()
        );
    }

    private CoDriver createCoDriver(Config config) {
        Config.CharacterConfig codriverConfig = config.getCodriver();
        if (codriverConfig == null) {
            return new CoDriver("Co-Driver", "af_bella", 
                    "friendly, chatty, safety-conscious", false);
        }
        
        return new CoDriver(
                "Co-Driver",
                codriverConfig.getVoice() != null ? codriverConfig.getVoice() : "af_bella",
                codriverConfig.getPersonality() != null ? codriverConfig.getPersonality() : 
                        "friendly, chatty, safety-conscious",
                codriverConfig.isEnabled()
        );
    }

    private Navigator createNavigator(Config config) {
        Config.CharacterConfig navigatorConfig = config.getNavigator();
        if (navigatorConfig == null) {
            return new Navigator("Navigator", "am_michael", 
                    "calm, clear, professional GPS voice", false);
        }
        
        return new Navigator(
                "Navigator",
                navigatorConfig.getVoice() != null ? navigatorConfig.getVoice() : "am_michael",
                navigatorConfig.getPersonality() != null ? navigatorConfig.getPersonality() : 
                        "calm, clear, professional GPS voice",
                navigatorConfig.isEnabled()
        );
    }

    // Getters

    public Dispatcher getDispatcher() {
        return dispatcher;
    }

    public CoDriver getCoDriver() {
        return coDriver;
    }

    public Navigator getNavigator() {
        return navigator;
    }
}
