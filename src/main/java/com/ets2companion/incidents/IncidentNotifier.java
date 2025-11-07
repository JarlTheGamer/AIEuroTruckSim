package com.ets2companion.incidents;

import com.ets2companion.characters.AIDriver;
import com.ets2companion.telemetry.models.Position;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Handles CB radio announcements for incidents.
 */
public class IncidentNotifier {
    private static final Logger logger = LoggerFactory.getLogger(IncidentNotifier.class);
    
    private static final double FIRST_ANNOUNCEMENT_DISTANCE_KM = 5.0;
    private static final double SECOND_ANNOUNCEMENT_DISTANCE_KM = 2.0;
    
    private final Random random;
    private final Map<String, Integer> announcementCount;  // Track how many times each incident was announced
    
    public IncidentNotifier() {
        this.random = new Random();
        this.announcementCount = new HashMap<>();
    }
    
    /**
     * Check if an incident should be announced and generate announcement.
     * 
     * @param incident The incident to check
     * @param playerPos Current player position
     * @param availableDrivers AI drivers available for announcement
     * @return Optional announcement event
     */
    public Optional<AnnouncementEvent> checkForAnnouncement(
            Incident incident, 
            Position playerPos, 
            List<AIDriver> availableDrivers) {
        
        if (availableDrivers.isEmpty()) {
            return Optional.empty();
        }
        
        double distanceKm = playerPos.distanceTo(incident.getLocation()) / 1000.0;
        int timesAnnounced = announcementCount.getOrDefault(incident.getId(), 0);
        
        // First announcement at 5km
        if (!incident.isAnnounced() && distanceKm <= FIRST_ANNOUNCEMENT_DISTANCE_KM) {
            incident.setAnnounced(true);
            announcementCount.put(incident.getId(), 1);
            
            AIDriver announcer = selectRandomDriver(availableDrivers);
            String prompt = generateAnnouncementPrompt(incident, distanceKm, announcer);
            
            logger.info("First announcement for incident {} at {:.1f}km", 
                       incident.getId(), distanceKm);
            
            return Optional.of(new AnnouncementEvent(announcer, prompt, incident));
        }
        
        // Second announcement at 2km if not yet passed
        if (incident.isAnnounced() && 
            timesAnnounced == 1 && 
            distanceKm <= SECOND_ANNOUNCEMENT_DISTANCE_KM &&
            !incident.hasPlayerPassed()) {
            
            announcementCount.put(incident.getId(), 2);
            
            AIDriver announcer = selectRandomDriver(availableDrivers);
            String prompt = generateReminderPrompt(incident, distanceKm, announcer);
            
            logger.info("Second announcement for incident {} at {:.1f}km", 
                       incident.getId(), distanceKm);
            
            return Optional.of(new AnnouncementEvent(announcer, prompt, incident));
        }
        
        return Optional.empty();
    }
    
    /**
     * Generate varied announcements from different AI drivers.
     * 
     * @param incident The incident
     * @param playerPos Player position
     * @param availableDrivers Available AI drivers
     * @return List of announcement events
     */
    public List<AnnouncementEvent> generateVariedAnnouncements(
            Incident incident,
            Position playerPos,
            List<AIDriver> availableDrivers) {
        
        List<AnnouncementEvent> announcements = new ArrayList<>();
        
        if (availableDrivers.isEmpty()) {
            return announcements;
        }
        
        // Generate 1-3 different announcements
        int count = 1 + random.nextInt(Math.min(3, availableDrivers.size()));
        List<AIDriver> selectedDrivers = selectMultipleDrivers(availableDrivers, count);
        
        double distanceKm = playerPos.distanceTo(incident.getLocation()) / 1000.0;
        
        for (AIDriver driver : selectedDrivers) {
            String prompt = generateAnnouncementPrompt(incident, distanceKm, driver);
            announcements.add(new AnnouncementEvent(driver, prompt, incident));
        }
        
        return announcements;
    }
    
    /**
     * Generate initial announcement prompt.
     */
    private String generateAnnouncementPrompt(Incident incident, double distanceKm, AIDriver driver) {
        String incidentDescription = getIncidentDescription(incident);
        String severityNote = getSeverityNote(incident);
        
        return String.format(
            "You are %s, a truck driver on CB radio. " +
            "You're warning other drivers about %s ahead (about %.0f km away). %s " +
            "Make a brief, realistic CB radio announcement. 1-2 sentences max. " +
            "Use trucker lingo if appropriate.",
            driver.getName(), incidentDescription, distanceKm, severityNote
        );
    }
    
    /**
     * Generate reminder announcement prompt.
     */
    private String generateReminderPrompt(Incident incident, double distanceKm, AIDriver driver) {
        String incidentDescription = getIncidentDescription(incident);
        
        return String.format(
            "You are %s, a truck driver on CB radio. " +
            "You're reminding drivers about %s that's now very close (about %.0f km). " +
            "Make a brief warning. 1-2 sentences max.",
            driver.getName(), incidentDescription, distanceKm
        );
    }
    
    /**
     * Get a description of the incident type.
     */
    private String getIncidentDescription(Incident incident) {
        switch (incident.getType()) {
            case COLLISION:
                return "an accident";
            case JACKKNIFE:
                return "a jackknifed truck";
            case BREAKDOWN:
                return "a breakdown on the shoulder";
            case ROLLOVER:
                return "a rollover";
            default:
                return "an incident";
        }
    }
    
    /**
     * Get a note about severity.
     */
    private String getSeverityNote(Incident incident) {
        switch (incident.getSeverity()) {
            case 1:
                return "It's on the shoulder, shouldn't slow you down much.";
            case 2:
                return "One lane is blocked, expect some delays.";
            case 3:
                return "Multiple lanes blocked, traffic is backing up.";
            default:
                return "";
        }
    }
    
    /**
     * Select a random driver from the list.
     */
    private AIDriver selectRandomDriver(List<AIDriver> drivers) {
        return drivers.get(random.nextInt(drivers.size()));
    }
    
    /**
     * Select multiple random drivers.
     */
    private List<AIDriver> selectMultipleDrivers(List<AIDriver> drivers, int count) {
        List<AIDriver> shuffled = new ArrayList<>(drivers);
        Collections.shuffle(shuffled, random);
        return shuffled.subList(0, Math.min(count, shuffled.size()));
    }
    
    /**
     * Clean up announcement tracking for removed incidents.
     */
    public void cleanupIncident(String incidentId) {
        announcementCount.remove(incidentId);
    }
    
    /**
     * Event containing announcement information.
     */
    public static class AnnouncementEvent {
        private final AIDriver announcer;
        private final String prompt;
        private final Incident incident;
        
        public AnnouncementEvent(AIDriver announcer, String prompt, Incident incident) {
            this.announcer = announcer;
            this.prompt = prompt;
            this.incident = incident;
        }
        
        public AIDriver getAnnouncer() {
            return announcer;
        }
        
        public String getPrompt() {
            return prompt;
        }
        
        public Incident getIncident() {
            return incident;
        }
    }
}
