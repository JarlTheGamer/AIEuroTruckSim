package com.ets2companion;

import com.ets2companion.aidrivers.AIDriverManager;
import com.ets2companion.audio.AudioPlayer;
import com.ets2companion.autopilot.AutopilotController;
import com.ets2companion.characters.CharacterManager;
import com.ets2companion.config.Config;
import com.ets2companion.config.ConfigException;
import com.ets2companion.dialogue.DialogueGenerator;
import com.ets2companion.events.EventDetector;
import com.ets2companion.incidents.IncidentManager;
import com.ets2companion.navigation.NavigationSystem;
import com.ets2companion.telemetry.TelemetryMonitor;
import com.ets2companion.traffic.TrafficManager;
import com.ets2companion.tts.TTSEngine;
import com.ets2companion.voice.ConversationRouter;
import com.ets2companion.voice.VoiceInputManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.CountDownLatch;

/**
 * Main entry point for the ETS2 AI Companion System.
 * Manages the application lifecycle and coordinates all components.
 */
public class Main {
    private static final Logger logger = LoggerFactory.getLogger(Main.class);
    private static final CountDownLatch shutdownLatch = new CountDownLatch(1);
    private static volatile boolean running = true;
    
    // Application components
    private static Config config;
    private static TelemetryMonitor telemetryMonitor;
    private static EventDetector eventDetector;
    private static DialogueGenerator dialogueGenerator;
    private static TTSEngine ttsEngine;
    private static AudioPlayer audioPlayer;
    private static CharacterManager characterManager;
    private static NavigationSystem navigationSystem;
    private static AIDriverManager aiDriverManager;
    private static AutopilotController autopilotController;
    private static VoiceInputManager voiceInputManager;
    private static TrafficManager trafficManager;
    private static IncidentManager incidentManager;

    public static void main(String[] args) {
        logger.info("Starting ETS2 AI Companion System...");
        
        // Register shutdown hook for graceful termination
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            logger.info("Shutdown signal received");
            shutdown();
        }));

        try {
            // Initialize application
            initialize();
            
            // Start main event loop
            logger.info("ETS2 AI Companion System is running. Press Ctrl+C to exit.");
            runEventLoop();
            
        } catch (InterruptedException e) {
            logger.error("Application interrupted", e);
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            logger.error("Fatal error in application", e);
            System.exit(1);
        }
        
        logger.info("ETS2 AI Companion System stopped");
    }

    /**
     * Initialize all application components.
     */
    private static void initialize() throws ConfigException {
        logger.info("Initializing application components...");
        
        // Load configuration
        config = Config.load(Paths.get("config.yaml"));
        logger.info("Configuration loaded successfully");
        logger.info("Dispatcher enabled: {}", config.getDispatcher().isEnabled());
        logger.info("Co-driver enabled: {}", config.getCodriver().isEnabled());
        logger.info("Navigator enabled: {}", config.getNavigator().isEnabled());
        logger.info("AI Drivers enabled: {}", config.getAiDrivers().isEnabled());
        logger.info("Ollama URL: {}", config.getServices().getOllama().getUrl());
        logger.info("Kokoro URL: {}", config.getServices().getKokoro().getUrl());
        
        // Initialize audio player
        logger.info("Initializing audio player...");
        audioPlayer = new AudioPlayer();
        
        // Initialize TTS engine
        logger.info("Initializing TTS engine...");
        Path tempDir = Paths.get("temp");
        ttsEngine = new TTSEngine(config.getServices().getKokoro().getUrl(), tempDir);
        if (ttsEngine.isAvailable()) {
            logger.info("Kokoro TTS is available");
        } else {
            logger.warn("Kokoro TTS is not available - audio synthesis will be disabled");
        }
        
        // Initialize dialogue generator
        logger.info("Initializing dialogue generator...");
        dialogueGenerator = new DialogueGenerator(
            config.getServices().getOllama().getModel(),
            config.getServices().getOllama().getUrl()
        );
        if (dialogueGenerator.isAvailable()) {
            logger.info("Ollama is available");
        } else {
            logger.warn("Ollama is not available - dialogue generation will use fallback responses");
        }
        
        // Initialize navigation system
        logger.info("Initializing navigation system...");
        navigationSystem = new NavigationSystem();
        
        // Initialize AI driver manager
        logger.info("Initializing AI driver manager...");
        aiDriverManager = new AIDriverManager(config.getAiDrivers().getMaxCount());
        
        // Initialize autopilot controller
        logger.info("Initializing autopilot controller...");
        autopilotController = new AutopilotController();
        
        // Initialize character manager
        logger.info("Initializing character manager...");
        characterManager = new CharacterManager(
            config,
            dialogueGenerator,
            ttsEngine,
            audioPlayer,
            navigationSystem,
            aiDriverManager,
            autopilotController
        );
        
        // Initialize event detector
        logger.info("Initializing event detector...");
        eventDetector = new EventDetector();
        
        // Initialize traffic manager
        logger.info("Initializing traffic manager...");
        trafficManager = new TrafficManager();
        
        // Initialize incident manager
        logger.info("Initializing incident manager...");
        incidentManager = new IncidentManager(config.getIncidents());
        
        // Initialize telemetry monitor
        logger.info("Initializing telemetry monitor...");
        telemetryMonitor = new TelemetryMonitor();
        
        // Initialize voice input manager if enabled
        if (config.getFeatures().isVoiceInput()) {
            logger.info("Initializing voice input manager...");
            
            // Initialize speech recognition engine
            var sttEngine = new com.ets2companion.voice.SpeechRecognitionEngine(
                config.getServices().getWhisper().getUrl(),
                config.getServices().getWhisper().getModel()
            );
            
            if (!sttEngine.isAvailable()) {
                logger.warn("Whisper STT service is not available - voice input will be disabled");
            } else {
                // Initialize conversation router
                var conversationRouter = new ConversationRouter();
                
                // Initialize voice input manager
                voiceInputManager = new VoiceInputManager(
                    sttEngine,
                    conversationRouter,
                    characterManager,
                    config.getAudio().getMicrophoneDevice(),
                    config.getVoiceInput().isFeedbackSound()
                );
                
                // Enable push-to-talk or voice activation based on config
                String mode = config.getVoiceInput().getMode();
                if ("push_to_talk".equals(mode) || "hybrid".equals(mode)) {
                    voiceInputManager.enablePushToTalk(config.getVoiceInput().getHotkey());
                    logger.info("Push-to-talk enabled with hotkey: {}", config.getVoiceInput().getHotkey());
                }
                if ("voice_activation".equals(mode) || "hybrid".equals(mode)) {
                    voiceInputManager.enableVoiceActivation(config.getVoiceInput().getVadThreshold());
                    logger.info("Voice activation enabled with threshold: {} dB", config.getVoiceInput().getVadThreshold());
                }
            }
        } else {
            logger.info("Voice input is disabled in configuration");
        }
        
        // Connect to telemetry (will auto-reconnect if game not running)
        logger.info("Starting telemetry monitor...");
        telemetryMonitor.connect();
        
        logger.info("Application initialization complete");
    }

    /**
     * Main event loop - polls telemetry and processes events.
     */
    private static void runEventLoop() throws InterruptedException {
        // The TelemetryMonitor handles its own polling loop internally
        // We just need to wait for shutdown signal
        
        // Set up telemetry callback to process events
        telemetryMonitor.setTelemetryCallback((previousTelemetry, currentTelemetry) -> {
            try {
                // Detect events from telemetry changes
                var events = eventDetector.detectEvents(previousTelemetry, currentTelemetry);
                
                // Update traffic manager and collect traffic events
                if (config.getFeatures().isTrafficJams()) {
                    var trafficEvents = trafficManager.update(currentTelemetry);
                    events.addAll(trafficEvents);
                }
                
                // Update incident manager and collect incident events
                if (config.getFeatures().isIncidents()) {
                    var incidentEvents = incidentManager.update(currentTelemetry, trafficManager);
                    events.addAll(incidentEvents);
                }
                
                // Update AI driver manager
                if (config.getAiDrivers().isEnabled()) {
                    aiDriverManager.update(currentTelemetry);
                }
                
                // Update autopilot if active
                if (autopilotController.isActive()) {
                    var route = navigationSystem.getCurrentRoute();
                    if (route != null) {
                        autopilotController.update(currentTelemetry, route);
                    }
                }
                
                // Voice input events are handled internally by VoiceInputManager
                // and routed to CharacterManager automatically
                
                // Route events to character manager
                for (var event : events) {
                    characterManager.handleEvent(event, currentTelemetry);
                }
                
            } catch (Exception e) {
                logger.error("Error processing telemetry", e);
            }
        });
        
        // Wait for shutdown signal
        shutdownLatch.await();
    }

    /**
     * Shutdown all application components gracefully.
     */
    private static void shutdown() {
        if (!running) {
            return;
        }
        
        running = false;
        logger.info("Shutting down application components...");
        
        // Stop voice input manager
        if (voiceInputManager != null) {
            logger.info("Stopping voice input manager...");
            voiceInputManager.shutdown();
        }
        
        // Stop telemetry monitor
        if (telemetryMonitor != null) {
            logger.info("Disconnecting from telemetry...");
            telemetryMonitor.disconnect();
        }
        
        // Stop audio player
        if (audioPlayer != null) {
            logger.info("Stopping audio player...");
            audioPlayer.stop();
            audioPlayer.shutdown();
        }
        
        logger.info("Application shutdown complete");
        shutdownLatch.countDown();
    }

    /**
     * Check if the application is running.
     */
    public static boolean isRunning() {
        return running;
    }
}
