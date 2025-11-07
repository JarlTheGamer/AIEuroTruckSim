package com.ets2companion.voice;

import com.ets2companion.characters.AIDriver;
import com.ets2companion.characters.Character;
import com.ets2companion.characters.CharacterManager;
import com.ets2companion.events.EventType;
import com.ets2companion.events.GameEvent;
import com.ets2companion.telemetry.models.TelemetryData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.AudioFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Manages voice input flow: activation → capture → transcription → routing.
 * Supports both push-to-talk and voice activation modes.
 */
public class VoiceInputManager {
    private static final Logger logger = LoggerFactory.getLogger(VoiceInputManager.class);
    
    private static final int MAX_RECORDING_DURATION_MS = 30000; // 30 seconds max
    
    private final SpeechRecognitionEngine sttEngine;
    private final ConversationRouter router;
    private final CharacterManager characterManager;
    private final String microphoneDevice;
    private final boolean feedbackSound;
    
    private PushToTalkHandler pttHandler;
    private VoiceActivityDetector vadDetector;
    private AudioCapture audioCapture;
    
    private boolean isListening;
    private boolean isPushToTalkMode;
    private long recordingStartTime;
    
    private final ExecutorService executorService;
    
    public VoiceInputManager(
        SpeechRecognitionEngine sttEngine,
        ConversationRouter router,
        CharacterManager characterManager,
        String microphoneDevice,
        boolean feedbackSound
    ) {
        this.sttEngine = sttEngine;
        this.router = router;
        this.characterManager = characterManager;
        this.microphoneDevice = microphoneDevice;
        this.feedbackSound = feedbackSound;
        this.isListening = false;
        this.isPushToTalkMode = true;
        this.executorService = Executors.newSingleThreadExecutor();
    }
    
    /**
     * Enable push-to-talk mode with specified hotkey.
     */
    public void enablePushToTalk(String hotkey) {
        isPushToTalkMode = true;
        
        if (pttHandler != null) {
            pttHandler.stop();
        }
        
        pttHandler = new PushToTalkHandler(hotkey);
        pttHandler.setStateChangeCallback(this::handlePushToTalkStateChange);
        pttHandler.start();
        
        logger.info("Push-to-talk enabled with hotkey: {}", hotkey);
    }
    
    /**
     * Enable voice activation mode with specified threshold.
     */
    public void enableVoiceActivation(double thresholdDb) {
        isPushToTalkMode = false;
        
        if (pttHandler != null) {
            pttHandler.stop();
            pttHandler = null;
        }
        
        AudioFormat format = new AudioFormat(16000, 16, 1, true, false);
        vadDetector = new VoiceActivityDetector(thresholdDb, format);
        
        // Start continuous monitoring
        startVoiceActivationMonitoring();
        
        logger.info("Voice activation enabled with threshold: {} dB", thresholdDb);
    }
    
    /**
     * Process voice input and route to appropriate character.
     */
    public void processVoiceInput(String transcribedText, TelemetryData telemetry, List<AIDriver> nearbyDrivers) {
        if (transcribedText == null || transcribedText.trim().isEmpty()) {
            logger.warn("Empty transcription, ignoring");
            return;
        }
        
        logger.info("Processing voice input: '{}'", transcribedText);
        
        // Determine target character
        Character targetCharacter = router.determineTarget(telemetry, nearbyDrivers);
        
        if (targetCharacter == null) {
            logger.warn("No character available to respond");
            return;
        }
        
        // Create PLAYER_SPEECH_INPUT event
        Map<String, Object> context = new HashMap<>();
        context.put("text", transcribedText);
        context.put("targetCharacter", targetCharacter.getName());
        
        GameEvent event = new GameEvent(EventType.PLAYER_SPEECH_INPUT, context);
        
        // Route to character manager for response generation
        characterManager.handleEvent(event, telemetry);
        
        logger.debug("Voice input routed to character: {}", targetCharacter.getName());
    }
    
    /**
     * Check if currently listening for voice input.
     */
    public boolean isListening() {
        return isListening;
    }
    
    /**
     * Shutdown the voice input manager.
     */
    public void shutdown() {
        if (pttHandler != null) {
            pttHandler.stop();
        }
        
        if (audioCapture != null && audioCapture.isRecording()) {
            audioCapture.stopCapture();
        }
        
        executorService.shutdown();
        
        logger.info("Voice input manager shut down");
    }
    
    /**
     * Handle push-to-talk state changes.
     */
    private void handlePushToTalkStateChange(boolean pressed) {
        if (pressed) {
            startListening();
        } else {
            stopListening();
        }
    }
    
    /**
     * Start listening and capturing audio.
     */
    private void startListening() {
        if (isListening) {
            return;
        }
        
        isListening = true;
        recordingStartTime = System.currentTimeMillis();
        
        audioCapture = new AudioCapture(microphoneDevice);
        audioCapture.startCapture();
        
        if (feedbackSound) {
            playFeedbackBeep();
        }
        
        logger.info("Started listening for voice input");
    }
    
    /**
     * Stop listening and process captured audio.
     */
    private void stopListening() {
        if (!isListening) {
            return;
        }
        
        isListening = false;
        
        if (audioCapture == null) {
            return;
        }
        
        audioCapture.stopCapture();
        byte[] audioData = audioCapture.getAudioData();
        AudioFormat audioFormat = audioCapture.getAudioFormat();
        
        logger.info("Stopped listening, captured {} bytes", audioData != null ? audioData.length : 0);
        
        // Process transcription asynchronously
        if (audioData != null && audioData.length > 0) {
            executorService.submit(() -> transcribeAndProcess(audioData, audioFormat));
        }
    }
    
    /**
     * Transcribe audio and process the result.
     */
    private void transcribeAndProcess(byte[] audioData, AudioFormat audioFormat) {
        try {
            logger.debug("Starting transcription...");
            
            String transcribedText = sttEngine.transcribe(audioData, audioFormat);
            
            if (transcribedText != null && !transcribedText.trim().isEmpty()) {
                // Note: We need telemetry and nearby drivers from the main loop
                // This will be called from the main event loop with proper context
                logger.info("Transcription complete: '{}'", transcribedText);
                
                // Store transcription for retrieval by main loop
                // (In practice, this would trigger an event or callback)
                
            } else {
                logger.warn("Transcription returned empty result");
            }
            
        } catch (Exception e) {
            logger.error("Error during transcription", e);
        }
    }
    
    /**
     * Start continuous monitoring for voice activation.
     */
    private void startVoiceActivationMonitoring() {
        executorService.submit(() -> {
            audioCapture = new AudioCapture(microphoneDevice);
            
            while (!isPushToTalkMode && !executorService.isShutdown()) {
                try {
                    // Continuously capture and analyze audio
                    if (!audioCapture.isRecording()) {
                        audioCapture.startCapture();
                    }
                    
                    Thread.sleep(100); // Check every 100ms
                    
                    byte[] audioData = audioCapture.getAudioData();
                    if (audioData != null && audioData.length > 0) {
                        boolean speaking = vadDetector.processAudio(audioData);
                        
                        if (speaking && !isListening) {
                            startListening();
                        } else if (!speaking && isListening) {
                            stopListening();
                        }
                    }
                    
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    logger.error("Error in voice activation monitoring", e);
                }
            }
        });
    }
    
    /**
     * Play a feedback beep when listening starts.
     */
    private void playFeedbackBeep() {
        // Optional: Play a short beep sound
        // This could use the AudioPlayer or a simple tone generator
        logger.debug("Feedback beep (not implemented)");
    }
    
    /**
     * Check if the STT service is available.
     */
    public boolean isSTTAvailable() {
        return sttEngine.isAvailable();
    }
}
