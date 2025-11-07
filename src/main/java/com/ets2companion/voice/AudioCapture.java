package com.ets2companion.voice;

import javax.sound.sampled.*;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Captures audio from the system microphone for speech recognition.
 * Supports 16kHz, 16-bit, mono format required by Whisper.
 */
public class AudioCapture {
    private static final Logger logger = LoggerFactory.getLogger(AudioCapture.class);
    
    private static final float SAMPLE_RATE = 16000.0f;
    private static final int SAMPLE_SIZE_BITS = 16;
    private static final int CHANNELS = 1; // Mono
    private static final boolean SIGNED = true;
    private static final boolean BIG_ENDIAN = false;
    
    private TargetDataLine microphone;
    private boolean isRecording;
    private ByteArrayOutputStream audioBuffer;
    private Thread captureThread;
    private final String deviceName;
    
    public AudioCapture(String deviceName) {
        this.deviceName = deviceName;
        this.isRecording = false;
    }
    
    /**
     * Start capturing audio from the microphone.
     */
    public void startCapture() {
        if (isRecording) {
            logger.warn("Audio capture already in progress");
            return;
        }
        
        try {
            AudioFormat format = new AudioFormat(
                SAMPLE_RATE,
                SAMPLE_SIZE_BITS,
                CHANNELS,
                SIGNED,
                BIG_ENDIAN
            );
            
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);
            
            if (!AudioSystem.isLineSupported(info)) {
                logger.error("Microphone line not supported");
                return;
            }
            
            microphone = (TargetDataLine) AudioSystem.getLine(info);
            microphone.open(format);
            microphone.start();
            
            audioBuffer = new ByteArrayOutputStream();
            isRecording = true;
            
            // Start capture thread
            captureThread = new Thread(this::captureAudio);
            captureThread.start();
            
            logger.info("Audio capture started");
            
        } catch (LineUnavailableException e) {
            logger.error("Failed to open microphone", e);
            isRecording = false;
        }
    }
    
    /**
     * Stop capturing audio and return the recorded data.
     */
    public void stopCapture() {
        if (!isRecording) {
            return;
        }
        
        isRecording = false;
        
        if (captureThread != null) {
            try {
                captureThread.join(1000);
            } catch (InterruptedException e) {
                logger.warn("Interrupted while waiting for capture thread", e);
                Thread.currentThread().interrupt();
            }
        }
        
        if (microphone != null) {
            microphone.stop();
            microphone.close();
        }
        
        logger.info("Audio capture stopped, captured {} bytes", 
            audioBuffer != null ? audioBuffer.size() : 0);
    }
    
    /**
     * Get the captured audio data.
     * @return Audio data as byte array, or null if no data captured
     */
    public byte[] getAudioData() {
        if (audioBuffer == null) {
            return null;
        }
        return audioBuffer.toByteArray();
    }
    
    /**
     * Check if currently recording.
     */
    public boolean isRecording() {
        return isRecording;
    }
    
    /**
     * Capture audio in a loop until stopped.
     */
    private void captureAudio() {
        byte[] buffer = new byte[4096];
        
        while (isRecording && microphone != null) {
            int bytesRead = microphone.read(buffer, 0, buffer.length);
            
            if (bytesRead > 0) {
                audioBuffer.write(buffer, 0, bytesRead);
            }
        }
    }
    
    /**
     * Get the audio format used for capture.
     */
    public AudioFormat getAudioFormat() {
        return new AudioFormat(
            SAMPLE_RATE,
            SAMPLE_SIZE_BITS,
            CHANNELS,
            SIGNED,
            BIG_ENDIAN
        );
    }
}
