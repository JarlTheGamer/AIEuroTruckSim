package com.ets2companion.incidents;

import com.ets2companion.config.Config;
import com.ets2companion.events.EventType;
import com.ets2companion.events.GameEvent;
import com.ets2companion.telemetry.models.Position;
import com.ets2companion.telemetry.models.TelemetryData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Manages crash events and road incidents.
 */
public class IncidentManager {
    private static final Logger logger = LoggerFactory.getLogger(IncidentManager.class);
    
    private static final int MAX_ACTIVE_INCIDENTS = 3;
    private static final double MIN_SPAWN_DISTANCE_KM = 2.0;
    private static final double MAX_SPAWN_DISTANCE_KM = 10.0;
    private static final double CLEANUP_DISTANCE_KM = 2.0;
    private static final double APPROACH_DISTANCE_KM = 1.0;
    private static final long INCIDENT_MAX_AGE_MS = 30 * 60 * 1000;  // 30 minutes
    
    private final Config.IncidentsConfig config;
    private final List<Incident> activeIncidents;
    private final IncidentSpawner spawner;
    private final IncidentNotifier notifier;
    private final Random random;
    private long lastCheckTime;
    private static final long CHECK_INTERVAL_MS = 5 * 60 * 1000;  // Check every 5 minutes
    
    public IncidentManager(Config.IncidentsConfig config) {
        this.config = config;
        this.activeIncidents = new ArrayList<>();
        this.spawner = new IncidentSpawner();
        this.notifier = new IncidentNotifier();
        this.random = new Random();
        this.lastCheckTime = System.currentTimeMillis();
        
        logger.info("Incident manager initialized (enabled: {})", 
                   config != null && config.isEnabled());
    }
    
    /**
     * Update incident system based on current telemetry.
     * Returns list of events generated.
     * 
     * @param telemetry Current telemetry data
     * @param trafficManager Traffic manager for creating traffic jams (optional)
     * @return List of generated events
     */
    public List<GameEvent> update(TelemetryData telemetry, 
                                  com.ets2companion.traffic.TrafficManager trafficManager) {
        List<GameEvent> events = new ArrayList<>();
        
        if (config == null || !config.isEnabled()) {
            return events;
        }
        
        Position playerPos = telemetry.getPosition();
        
        // Check for new incident generation
        long currentTime = System.currentTimeMillis();
        if (currentTime - lastCheckTime >= CHECK_INTERVAL_MS) {
            checkForIncident(playerPos, trafficManager);
            lastCheckTime = currentTime;
        }
        
        // Check for incidents to announce or approach
        for (Incident incident : activeIncidents) {
            double distanceKm = playerPos.distanceTo(incident.getLocation()) / 1000.0;
            
            // Generate CRASH_AHEAD event when incident is announced
            if (!incident.isAnnounced() && distanceKm <= 5.0) {
                Map<String, Object> context = new HashMap<>();
                context.put("incident", incident);
                context.put("distance_km", distanceKm);
                events.add(new GameEvent(EventType.CRASH_AHEAD, context));
                logger.debug("Generated CRASH_AHEAD event for incident {}", incident.getId());
            }
            
            // Generate CRASH_SCENE_APPROACHED event when player is close
            if (distanceKm <= APPROACH_DISTANCE_KM && !incident.hasPlayerPassed()) {
                Map<String, Object> context = new HashMap<>();
                context.put("incident", incident);
                context.put("distance_km", distanceKm);
                events.add(new GameEvent(EventType.CRASH_SCENE_APPROACHED, context));
                logger.debug("Generated CRASH_SCENE_APPROACHED event for incident {}", incident.getId());
            }
            
            // Mark as passed when player goes beyond incident
            if (!incident.hasPlayerPassed() && 
                incident.getLocation().getX() < playerPos.getX()) {
                incident.setPlayerPassed(true);
                logger.info("Player passed incident {}", incident.getId());
            }
        }
        
        // Clean up old or passed incidents
        cleanupIncidents(playerPos, currentTime);
        
        return events;
    }
    
    /**
     * Check if a new incident should be generated.
     */
    private void checkForIncident(Position playerPos, 
                                  com.ets2companion.traffic.TrafficManager trafficManager) {
        // Don't spawn if at max capacity
        if (activeIncidents.size() >= MAX_ACTIVE_INCIDENTS) {
            return;
        }
        
        // Calculate probability per check (5 minutes)
        double probabilityPerCheck = (config.getFrequencyPerHour() / 60.0) * 5.0;
        
        if (random.nextDouble() < probabilityPerCheck) {
            // Generate incident 2-10 km ahead
            double distance = MIN_SPAWN_DISTANCE_KM + 
                            random.nextDouble() * (MAX_SPAWN_DISTANCE_KM - MIN_SPAWN_DISTANCE_KM);
            Position location = calculateAheadPosition(playerPos, distance);
            
            IncidentType type = selectRandomType();
            int severity = selectRandomSeverity();
            
            createIncident(location, type, severity, trafficManager);
        }
    }
    
    /**
     * Create a new incident at the specified location.
     * 
     * @param location Incident location
     * @param type Incident type
     * @param severity Severity (1-3)
     * @param trafficManager Traffic manager for creating traffic jams (optional)
     */
    public void createIncident(Position location, IncidentType type, int severity,
                              com.ets2companion.traffic.TrafficManager trafficManager) {
        Incident incident = new Incident(location, type, severity);
        
        // Spawn vehicles at incident location
        spawner.spawnVehicles(incident);
        
        activeIncidents.add(incident);
        
        logger.info("Created {} incident (severity {}) with {} vehicles", 
                   incident.getType(), 
                   incident.getSeverity(),
                   incident.getInvolvedVehicles().size());
        
        // Trigger traffic jam for moderate/severe incidents
        if (incident.causesTrafficJam() && trafficManager != null) {
            com.ets2companion.traffic.TrafficJamType jamType = 
                com.ets2companion.traffic.TrafficJamType.ACCIDENT;
            long duration = 5 * 60 * 1000; // 5 minutes for incident-caused jams
            
            trafficManager.createTrafficJam(location, jamType, severity, duration);
            logger.info("Created traffic jam for incident {}", incident.getId());
        }
    }
    
    /**
     * Select a random incident type based on configured distribution.
     */
    private IncidentType selectRandomType() {
        if (config.getTypes() == null) {
            // Default distribution
            double rand = random.nextDouble();
            if (rand < 0.4) return IncidentType.COLLISION;
            if (rand < 0.7) return IncidentType.JACKKNIFE;
            if (rand < 0.9) return IncidentType.BREAKDOWN;
            return IncidentType.ROLLOVER;
        }
        
        double rand = random.nextDouble();
        double cumulative = 0.0;
        
        cumulative += config.getTypes().getCollision();
        if (rand < cumulative) return IncidentType.COLLISION;
        
        cumulative += config.getTypes().getJackknife();
        if (rand < cumulative) return IncidentType.JACKKNIFE;
        
        cumulative += config.getTypes().getBreakdown();
        if (rand < cumulative) return IncidentType.BREAKDOWN;
        
        return IncidentType.ROLLOVER;
    }
    
    /**
     * Select a random severity based on configured distribution.
     */
    private int selectRandomSeverity() {
        if (config.getSeverityDistribution() == null) {
            // Default distribution
            double rand = random.nextDouble();
            if (rand < 0.5) return 1;  // Minor
            if (rand < 0.8) return 2;  // Moderate
            return 3;  // Severe
        }
        
        double rand = random.nextDouble();
        double cumulative = 0.0;
        
        cumulative += config.getSeverityDistribution().getMinor();
        if (rand < cumulative) return 1;
        
        cumulative += config.getSeverityDistribution().getModerate();
        if (rand < cumulative) return 2;
        
        return 3;
    }
    
    /**
     * Calculate a position ahead of the player.
     */
    private Position calculateAheadPosition(Position playerPos, double distanceKm) {
        // Simple forward projection (in real implementation, would follow road)
        // For now, just offset in X direction
        double offsetMeters = distanceKm * 1000.0;
        return new Position(
            playerPos.getX() + offsetMeters,
            playerPos.getY(),
            playerPos.getZ()
        );
    }
    
    /**
     * Clean up old or passed incidents.
     */
    private void cleanupIncidents(Position playerPos, long currentTime) {
        Iterator<Incident> iterator = activeIncidents.iterator();
        while (iterator.hasNext()) {
            Incident incident = iterator.next();
            
            double distanceKm = playerPos.distanceTo(incident.getLocation()) / 1000.0;
            long age = currentTime - incident.getTimestamp();
            
            // Remove if player passed by 2km or incident is too old
            if (incident.hasPlayerPassed() && distanceKm > CLEANUP_DISTANCE_KM) {
                logger.info("Clearing incident {} (player passed)", incident.getId());
                notifier.cleanupIncident(incident.getId());
                iterator.remove();
            } else if (age > INCIDENT_MAX_AGE_MS) {
                logger.info("Clearing incident {} (expired)", incident.getId());
                notifier.cleanupIncident(incident.getId());
                iterator.remove();
            }
        }
    }
    
    /**
     * Get all active incidents.
     */
    public List<Incident> getActiveIncidents() {
        return new ArrayList<>(activeIncidents);
    }
    
    /**
     * Get incidents ahead of the player within a certain distance.
     */
    public List<Incident> getIncidentsAhead(Position playerPos, double maxDistanceKm) {
        List<Incident> incidentsAhead = new ArrayList<>();
        
        for (Incident incident : activeIncidents) {
            double distanceKm = playerPos.distanceTo(incident.getLocation()) / 1000.0;
            
            // Check if ahead (simple X-axis check, in real implementation would check road direction)
            if (incident.getLocation().getX() > playerPos.getX() && 
                distanceKm <= maxDistanceKm &&
                !incident.hasPlayerPassed()) {
                incidentsAhead.add(incident);
            }
        }
        
        return incidentsAhead;
    }
    
    /**
     * Clear a specific incident.
     */
    public void clearIncident(Incident incident) {
        activeIncidents.remove(incident);
        notifier.cleanupIncident(incident.getId());
        logger.info("Manually cleared incident {}", incident.getId());
    }
    
    /**
     * Get the incident notifier for CB announcements.
     */
    public IncidentNotifier getNotifier() {
        return notifier;
    }
}
