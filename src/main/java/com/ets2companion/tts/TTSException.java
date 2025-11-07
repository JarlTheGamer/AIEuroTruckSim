package com.ets2companion.tts;

/**
 * Exception thrown when TTS operations fail.
 */
public class TTSException extends Exception {
    
    public TTSException(String message) {
        super(message);
    }
    
    public TTSException(String message, Throwable cause) {
        super(message, cause);
    }
}
