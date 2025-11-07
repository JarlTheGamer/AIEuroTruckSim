package com.ets2companion.tts;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/**
 * Service layer for TTS operations with error handling and fallback behavior.
 */
public class TTSService {
    
    private static final Logger logger = LoggerFactory.getLogger(TTSService.class);
    
    private final TTSEngine ttsEngine;
    private final AudioFileManager fileManager;
    private boolean kokoroAvailable;
    
    /**
     * Create a new TTSService.
     * 
     * @param ttsEngine TTS engine instance
     * @param fileManager Audio file manager instance
     */
    public TTSService(TTSEngine ttsEngine, AudioFileManager fileManager) {
        this.ttsEngine = ttsEngine;
        this.fileManager = fileManager;
        this.kokoroAvailable = checkAvailability();
    }
    
    /**
     * Synthesize speech from text with error handling.
     * 
     * @param text Text to convert to speech
     * @param voiceProfile Voice profile to use
     * @return Path to audio file, or null if synthesis failed
     */
    public Path synthesize(String text, String voiceProfile) {
        // Check if Kokoro is available
        if (!kokoroAvailable) {
            logger.warn("Kokoro TTS is unavailable, skipping audio synthesis");
            logTextToConsole(text, voiceProfile);
            return null;
        }
        
        try {
            Path audioFile = ttsEngine.synthesize(text, voiceProfile);
            logger.info("Successfully synthesized speech for voice '{}'", voiceProfile);
            return audioFile;
            
        } catch (TTSException e) {
            logger.error("Failed to synthesize speech: {}", e.getMessage(), e);
            logTextToConsole(text, voiceProfile);
            
            // Check if Kokoro is still available
            kokoroAvailable = checkAvailability();
            
            return null;
        }
    }
    
    /**
     * Check if Kokoro TTS service is available.
     * 
     * @return true if available, false otherwise
     */
    public boolean checkAvailability() {
        boolean available = ttsEngine.isAvailable();
        
        if (available && !kokoroAvailable) {
            logger.info("Kokoro TTS service is now available");
        } else if (!available && kokoroAvailable) {
            logger.warn("Kokoro TTS service is no longer available");
        }
        
        kokoroAvailable = available;
        return available;
    }
    
    /**
     * Check if Kokoro is currently available.
     * 
     * @return true if available, false otherwise
     */
    public boolean isAvailable() {
        return kokoroAvailable;
    }
    
    /**
     * Log text to console when TTS fails.
     * 
     * @param text Text that would have been spoken
     * @param voiceProfile Voice profile that would have been used
     */
    private void logTextToConsole(String text, String voiceProfile) {
        logger.info("[{}]: {}", voiceProfile, text);
        System.out.println(String.format("[%s]: %s", voiceProfile, text));
    }
    
    /**
     * Delete an audio file after playback.
     * 
     * @param audioFile Path to the audio file
     */
    public void deleteAudioFile(Path audioFile) {
        if (audioFile != null) {
            fileManager.deleteFile(audioFile);
        }
    }
    
    /**
     * Shutdown the TTS service.
     */
    public void shutdown() {
        logger.info("Shutting down TTSService");
        fileManager.shutdown();
    }
}
