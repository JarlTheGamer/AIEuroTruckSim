package com.ets2companion.dialogue;

import com.ets2companion.events.EventType;

import java.util.*;

/**
 * Provides pre-defined fallback responses when dialogue generation fails.
 * Used when Ollama is unavailable or times out.
 */
public class FallbackResponses {
    
    private static final Random random = new Random();
    
    // Fallback responses for each event type
    private static final Map<EventType, List<String>> DISPATCHER_RESPONSES = new HashMap<>();
    private static final Map<EventType, List<String>> CODRIVER_RESPONSES = new HashMap<>();
    private static final Map<EventType, List<String>> NAVIGATOR_RESPONSES = new HashMap<>();
    private static final Map<EventType, List<String>> AI_DRIVER_RESPONSES = new HashMap<>();
    
    static {
        initializeDispatcherResponses();
        initializeCoDriverResponses();
        initializeNavigatorResponses();
        initializeAIDriverResponses();
    }
    
    /**
     * Get a fallback response for a specific character and event type.
     * 
     * @param characterName Name of the character (e.g., "Dispatcher", "Co-Driver")
     * @param eventType Type of event
     * @return Random fallback response
     */
    public static String getFallbackResponse(String characterName, EventType eventType) {
        Map<EventType, List<String>> responses = getResponsesForCharacter(characterName);
        
        List<String> eventResponses = responses.get(eventType);
        if (eventResponses == null || eventResponses.isEmpty()) {
            return getGenericResponse(characterName);
        }
        
        return eventResponses.get(random.nextInt(eventResponses.size()));
    }
    
    /**
     * Get the appropriate response map for a character.
     */
    private static Map<EventType, List<String>> getResponsesForCharacter(String characterName) {
        String lowerName = characterName.toLowerCase();
        
        if (lowerName.contains("dispatcher")) {
            return DISPATCHER_RESPONSES;
        } else if (lowerName.contains("codriver") || lowerName.contains("co-driver")) {
            return CODRIVER_RESPONSES;
        } else if (lowerName.contains("navigator")) {
            return NAVIGATOR_RESPONSES;
        } else {
            return AI_DRIVER_RESPONSES;
        }
    }
    
    /**
     * Get a generic response when no specific response is available.
     */
    private static String getGenericResponse(String characterName) {
        String lowerName = characterName.toLowerCase();
        
        if (lowerName.contains("dispatcher")) {
            return "Keep up the good work out there.";
        } else if (lowerName.contains("codriver") || lowerName.contains("co-driver")) {
            return "Everything's looking good from here.";
        } else if (lowerName.contains("navigator")) {
            return "Continue on current route.";
        } else {
            return "10-4, good buddy.";
        }
    }
    
    /**
     * Initialize dispatcher fallback responses.
     */
    private static void initializeDispatcherResponses() {
        DISPATCHER_RESPONSES.put(EventType.JOB_ACCEPTED, Arrays.asList(
            "Alright, you've got a delivery to make. Don't be late.",
            "New job assigned. Get it done on time.",
            "You're on the clock now. Make it count."
        ));
        
        DISPATCHER_RESPONSES.put(EventType.JOB_COMPLETED, Arrays.asList(
            "Good work. Payment's been processed.",
            "Delivery confirmed. Not bad.",
            "Job complete. Keep this up and we'll have more work for you."
        ));
        
        DISPATCHER_RESPONSES.put(EventType.JOB_LATE, Arrays.asList(
            "You're running late. This better not become a habit.",
            "Late delivery means unhappy customers. Step on it.",
            "Time is money. Get moving."
        ));
        
        DISPATCHER_RESPONSES.put(EventType.COLLISION, Arrays.asList(
            "What was that? Keep the truck in one piece!",
            "Damage reports cost money. Be more careful.",
            "That's coming out of your paycheck if it keeps happening."
        ));
    }
    
    /**
     * Initialize co-driver fallback responses.
     */
    private static void initializeCoDriverResponses() {
        CODRIVER_RESPONSES.put(EventType.COLLISION, Arrays.asList(
            "Whoa! You okay? That was a pretty good hit.",
            "Easy there! Let's try to avoid those, yeah?",
            "Ouch! Maybe slow down a bit?",
            "That's gonna leave a mark. You alright?"
        ));
        
        CODRIVER_RESPONSES.put(EventType.SPEEDING, Arrays.asList(
            "Hey, you're going a bit fast there. Might want to ease off.",
            "Speed limit's lower here. Let's not get a ticket.",
            "Slow down a little, we're not in a race!",
            "Easy on the gas, we'll get there."
        ));
        
        CODRIVER_RESPONSES.put(EventType.IDLE_DRIVING, Arrays.asList(
            "Nice smooth driving. This is relaxing.",
            "Beautiful day for a drive, isn't it?",
            "You're doing great. Keep it steady.",
            "I could get used to this. Smooth sailing.",
            "Everything's looking good from over here."
        ));
        
        CODRIVER_RESPONSES.put(EventType.JOB_COMPLETED, Arrays.asList(
            "Nice! Another one in the books.",
            "We made it! Good driving.",
            "That went well. Ready for the next one?"
        ));
    }
    
    /**
     * Initialize navigator fallback responses.
     */
    private static void initializeNavigatorResponses() {
        NAVIGATOR_RESPONSES.put(EventType.NAVIGATION_TURN, Arrays.asList(
            "Prepare to turn ahead.",
            "Turn coming up.",
            "Make the turn at the next intersection."
        ));
        
        NAVIGATOR_RESPONSES.put(EventType.JOB_ACCEPTED, Arrays.asList(
            "Route calculated. Follow the highlighted path.",
            "Navigation active. Proceed to destination.",
            "Route set. Beginning navigation."
        ));
    }
    
    /**
     * Initialize AI driver fallback responses.
     */
    private static void initializeAIDriverResponses() {
        AI_DRIVER_RESPONSES.put(EventType.AI_DRIVER_NEARBY, Arrays.asList(
            "Hey there, good to see another truck on the road.",
            "Howdy! Nice day for hauling.",
            "10-4, got you on the CB.",
            "Good to have some company out here."
        ));
        
        AI_DRIVER_RESPONSES.put(EventType.AI_DRIVER_PASSING, Arrays.asList(
            "Passing on your left, buddy.",
            "Coming around ya. Safe travels.",
            "On your six, moving past.",
            "Overtaking. Keep it steady."
        ));
        
        AI_DRIVER_RESPONSES.put(EventType.IDLE_DRIVING, Arrays.asList(
            "Roads are pretty clear today.",
            "Making good time out here.",
            "Long haul, but that's the job.",
            "Another mile, another dollar."
        ));
    }
}
