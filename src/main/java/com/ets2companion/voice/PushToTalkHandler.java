package com.ets2companion.voice;

import com.github.kwhat.jnativehook.GlobalScreen;
import com.github.kwhat.jnativehook.NativeHookException;
import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;
import com.github.kwhat.jnativehook.keyboard.NativeKeyListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Handles push-to-talk functionality using global hotkey detection.
 * Uses JNativeHook to monitor keyboard events system-wide.
 */
public class PushToTalkHandler implements NativeKeyListener {
    private static final Logger logger = LoggerFactory.getLogger(PushToTalkHandler.class);
    
    private final int hotkeyCode;
    private boolean isPressed;
    private Consumer<Boolean> stateChangeCallback;
    
    // Map of common key names to NativeKeyEvent codes
    private static final Map<String, Integer> KEY_MAP = new HashMap<>();
    
    static {
        KEY_MAP.put("Right Ctrl", NativeKeyEvent.VC_CONTROL_R);
        KEY_MAP.put("Left Ctrl", NativeKeyEvent.VC_CONTROL_L);
        KEY_MAP.put("Right Shift", NativeKeyEvent.VC_SHIFT_R);
        KEY_MAP.put("Left Shift", NativeKeyEvent.VC_SHIFT_L);
        KEY_MAP.put("Right Alt", NativeKeyEvent.VC_ALT_R);
        KEY_MAP.put("Left Alt", NativeKeyEvent.VC_ALT_L);
        KEY_MAP.put("Space", NativeKeyEvent.VC_SPACE);
        KEY_MAP.put("F1", NativeKeyEvent.VC_F1);
        KEY_MAP.put("F2", NativeKeyEvent.VC_F2);
        KEY_MAP.put("F3", NativeKeyEvent.VC_F3);
        KEY_MAP.put("F4", NativeKeyEvent.VC_F4);
        KEY_MAP.put("F5", NativeKeyEvent.VC_F5);
        KEY_MAP.put("F6", NativeKeyEvent.VC_F6);
        KEY_MAP.put("F7", NativeKeyEvent.VC_F7);
        KEY_MAP.put("F8", NativeKeyEvent.VC_F8);
        KEY_MAP.put("F9", NativeKeyEvent.VC_F9);
        KEY_MAP.put("F10", NativeKeyEvent.VC_F10);
        KEY_MAP.put("F11", NativeKeyEvent.VC_F11);
        KEY_MAP.put("F12", NativeKeyEvent.VC_F12);
    }
    
    public PushToTalkHandler(String hotkeyName) {
        this.hotkeyCode = getKeyCode(hotkeyName);
        this.isPressed = false;
        
        if (this.hotkeyCode == -1) {
            logger.error("Unknown hotkey: {}", hotkeyName);
            throw new IllegalArgumentException("Unknown hotkey: " + hotkeyName);
        }
        
        logger.info("Push-to-talk configured for key: {} (code: {})", hotkeyName, hotkeyCode);
    }
    
    /**
     * Start monitoring for hotkey presses.
     */
    public void start() {
        try {
            // Disable JNativeHook logging to reduce console spam
            java.util.logging.Logger jnhLogger = java.util.logging.Logger.getLogger(GlobalScreen.class.getPackage().getName());
            jnhLogger.setLevel(java.util.logging.Level.WARNING);
            
            GlobalScreen.registerNativeHook();
            GlobalScreen.addNativeKeyListener(this);
            
            logger.info("Push-to-talk handler started");
            
        } catch (NativeHookException e) {
            logger.error("Failed to register native hook", e);
        }
    }
    
    /**
     * Stop monitoring for hotkey presses.
     */
    public void stop() {
        try {
            GlobalScreen.removeNativeKeyListener(this);
            GlobalScreen.unregisterNativeHook();
            
            logger.info("Push-to-talk handler stopped");
            
        } catch (NativeHookException e) {
            logger.error("Failed to unregister native hook", e);
        }
    }
    
    /**
     * Set callback for hotkey state changes.
     * @param callback Called with true when pressed, false when released
     */
    public void setStateChangeCallback(Consumer<Boolean> callback) {
        this.stateChangeCallback = callback;
    }
    
    /**
     * Check if hotkey is currently pressed.
     */
    public boolean isPressed() {
        return isPressed;
    }
    
    @Override
    public void nativeKeyPressed(NativeKeyEvent e) {
        if (e.getKeyCode() == hotkeyCode && !isPressed) {
            isPressed = true;
            logger.debug("Push-to-talk key pressed");
            
            if (stateChangeCallback != null) {
                stateChangeCallback.accept(true);
            }
        }
    }
    
    @Override
    public void nativeKeyReleased(NativeKeyEvent e) {
        if (e.getKeyCode() == hotkeyCode && isPressed) {
            isPressed = false;
            logger.debug("Push-to-talk key released");
            
            if (stateChangeCallback != null) {
                stateChangeCallback.accept(false);
            }
        }
    }
    
    /**
     * Get the native key code for a key name.
     */
    private int getKeyCode(String keyName) {
        return KEY_MAP.getOrDefault(keyName, -1);
    }
}
