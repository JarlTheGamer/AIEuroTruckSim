package com.ets2companion.voice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Detects voice activity in audio streams using energy-based detection.
 * Monitors audio amplitude to determine when speech starts and ends.
 */
public class VoiceActivityDetector {
    private static final Logger logger = LoggerFactory.getLogger(VoiceActivityDetector.class);
    
    private static final int WINDOW_SIZE_MS = 100;
    private static final int SPEECH_START_WINDOWS = 3;  // Consecutive windows to confirm speech
    private static final int SPEECH_END_WINDOWS = 10;   // Consecutive silent windows to end speech
    
    private final double thresholdDb;
    private final AudioFormat audioFormat;
    private final int samplesPerWindow;
    
    private double calibratedThreshold;
    private int consecutiveSpeechWindows;
    private int consecutiveSilenceWindows;
    private boolean isSpeaking;
    private boolean isCalibrated;
    
    public VoiceActivityDetector(double thresholdDb, AudioFormat audioFormat) {
        this.thresholdDb = thresholdDb;
        this.audioFormat = audioFormat;
        this.samplesPerWindow = (int) (audioFormat.getSampleRate() * WINDOW_SIZE_MS / 1000);
        this.calibratedThreshold = thresholdDb;
        this.consecutiveSpeechWindows = 0;
        this.consecutiveSilenceWindows = 0;
        this.isSpeaking = false;
        this.isCalibrated = false;
        
        logger.info("VAD initialized with threshold: {} dB, window size: {} ms", 
            thresholdDb, WINDOW_SIZE_MS);
    }
    
    /**
     * Process audio data and detect voice activity.
     * @param audioData Audio samples (16-bit PCM)
     * @return true if speech detected, false otherwise
     */
    public boolean processAudio(byte[] audioData) {
        if (audioData == null || audioData.length == 0) {
            return false;
        }
        
        // Calculate RMS energy for this audio chunk
        double energyDb = calculateEnergyDb(audioData);
        
        // Auto-calibrate threshold based on ambient noise
        if (!isCalibrated) {
            calibratedThreshold = energyDb + 10; // 10 dB above ambient
            isCalibrated = true;
            logger.info("VAD calibrated to {} dB (ambient: {} dB)", calibratedThreshold, energyDb);
        }
        
        // Use the higher of configured threshold or calibrated threshold
        double effectiveThreshold = Math.max(thresholdDb, calibratedThreshold);
        
        // Check if energy exceeds threshold
        if (energyDb > effectiveThreshold) {
            consecutiveSpeechWindows++;
            consecutiveSilenceWindows = 0;
            
            // Speech detected if threshold exceeded for required consecutive windows
            if (!isSpeaking && consecutiveSpeechWindows >= SPEECH_START_WINDOWS) {
                isSpeaking = true;
                logger.debug("Speech started (energy: {} dB)", energyDb);
                return true;
            }
            
        } else {
            consecutiveSilenceWindows++;
            consecutiveSpeechWindows = 0;
            
            // Speech ended if silence for required consecutive windows
            if (isSpeaking && consecutiveSilenceWindows >= SPEECH_END_WINDOWS) {
                isSpeaking = false;
                logger.debug("Speech ended (energy: {} dB)", energyDb);
                return false;
            }
        }
        
        return isSpeaking;
    }
    
    /**
     * Check if currently detecting speech.
     */
    public boolean isSpeaking() {
        return isSpeaking;
    }
    
    /**
     * Reset the detector state.
     */
    public void reset() {
        consecutiveSpeechWindows = 0;
        consecutiveSilenceWindows = 0;
        isSpeaking = false;
        isCalibrated = false;
        logger.debug("VAD reset");
    }
    
    /**
     * Manually calibrate the threshold based on ambient noise.
     * @param ambientAudioData Sample of ambient noise
     */
    public void calibrate(byte[] ambientAudioData) {
        if (ambientAudioData == null || ambientAudioData.length == 0) {
            return;
        }
        
        double ambientEnergyDb = calculateEnergyDb(ambientAudioData);
        calibratedThreshold = ambientEnergyDb + 10; // 10 dB above ambient
        isCalibrated = true;
        
        logger.info("VAD manually calibrated to {} dB (ambient: {} dB)", 
            calibratedThreshold, ambientEnergyDb);
    }
    
    /**
     * Calculate RMS energy in decibels.
     */
    private double calculateEnergyDb(byte[] audioData) {
        // Convert bytes to 16-bit samples
        ByteBuffer buffer = ByteBuffer.wrap(audioData);
        buffer.order(ByteOrder.LITTLE_ENDIAN);
        
        double sumSquares = 0.0;
        int sampleCount = audioData.length / 2; // 16-bit = 2 bytes per sample
        
        for (int i = 0; i < sampleCount; i++) {
            if (buffer.remaining() >= 2) {
                short sample = buffer.getShort();
                sumSquares += sample * sample;
            }
        }
        
        if (sampleCount == 0) {
            return -100.0; // Very low energy
        }
        
        // Calculate RMS
        double rms = Math.sqrt(sumSquares / sampleCount);
        
        // Convert to decibels (reference: max 16-bit value)
        double maxAmplitude = 32768.0;
        double db = 20 * Math.log10(rms / maxAmplitude);
        
        return db;
    }
    
    /**
     * Get the current effective threshold.
     */
    public double getEffectiveThreshold() {
        return isCalibrated ? Math.max(thresholdDb, calibratedThreshold) : thresholdDb;
    }
}
