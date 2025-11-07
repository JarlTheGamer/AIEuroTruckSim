package com.ets2companion.config;

/**
 * Exception thrown when configuration loading or validation fails.
 */
public class ConfigException extends Exception {
    
    public ConfigException(String message) {
        super(message);
    }
    
    public ConfigException(String message, Throwable cause) {
        super(message, cause);
    }
}
