package com.ets2companion.dialogue;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

/**
 * Manages conversation history for a character.
 * Maintains the last N exchanges to provide context for dialogue generation.
 */
public class ConversationHistory {
    
    private static final int MAX_HISTORY_SIZE = 5;
    
    private final LinkedList<String> history;
    private final String characterName;
    
    /**
     * Create a new conversation history for a character.
     * 
     * @param characterName Name of the character
     */
    public ConversationHistory(String characterName) {
        this.characterName = characterName;
        this.history = new LinkedList<>();
    }
    
    /**
     * Add a user input to the conversation history.
     * 
     * @param userInput The user's input text
     */
    public void addUserInput(String userInput) {
        if (userInput == null || userInput.isEmpty()) {
            return;
        }
        
        String entry = "User: " + userInput;
        addEntry(entry);
    }
    
    /**
     * Add a character response to the conversation history.
     * 
     * @param response The character's response text
     */
    public void addResponse(String response) {
        if (response == null || response.isEmpty()) {
            return;
        }
        
        String entry = characterName + ": " + response;
        addEntry(entry);
    }
    
    /**
     * Add an exchange (both user input and character response) to the history.
     * 
     * @param userInput The user's input text
     * @param response The character's response text
     */
    public void addExchange(String userInput, String response) {
        addUserInput(userInput);
        addResponse(response);
    }
    
    /**
     * Add an entry to the history, maintaining the maximum size.
     */
    private void addEntry(String entry) {
        history.add(entry);
        
        // Remove oldest entries if we exceed the maximum size
        while (history.size() > MAX_HISTORY_SIZE * 2) {  // *2 because each exchange has 2 entries
            history.removeFirst();
        }
    }
    
    /**
     * Get the conversation history as a list of strings.
     * 
     * @return List of conversation entries (most recent last)
     */
    public List<String> getHistory() {
        return new ArrayList<>(history);
    }
    
    /**
     * Get the number of entries in the history.
     * 
     * @return Number of entries
     */
    public int size() {
        return history.size();
    }
    
    /**
     * Check if the history is empty.
     * 
     * @return true if empty, false otherwise
     */
    public boolean isEmpty() {
        return history.isEmpty();
    }
    
    /**
     * Clear all conversation history.
     */
    public void clear() {
        history.clear();
    }
    
    /**
     * Get the character name associated with this history.
     * 
     * @return Character name
     */
    public String getCharacterName() {
        return characterName;
    }
    
    @Override
    public String toString() {
        return String.format("ConversationHistory(character=%s, entries=%d)", 
                characterName, history.size());
    }
}
