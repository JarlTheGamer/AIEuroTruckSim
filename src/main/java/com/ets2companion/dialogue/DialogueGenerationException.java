package com.ets2companion.dialogue;

/**
 * Exception thrown when dialogue generation fails.
 */
public class DialogueGenerationException extends Exception {
    
    public DialogueGenerationException(String message) {
        super(message);
    }
    
    public DialogueGenerationException(String message, Throwable cause) {
        super(message, cause);
    }
}
