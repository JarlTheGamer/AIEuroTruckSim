package com.ets2companion.incidents;

import com.ets2companion.telemetry.models.Position;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Spawns vehicles at incident locations.
 */
public class IncidentSpawner {
    private static final Logger logger = LoggerFactory.getLogger(IncidentSpawner.class);
    
    private static final String[] TRUCK_MODELS = {
        "Scania R730",
        "Volvo FH16",
        "Mercedes Actros",
        "MAN TGX",
        "DAF XF",
        "Iveco Stralis"
    };
    
    private static final String[] CAR_MODELS = {
        "Sedan",
        "SUV",
        "Van"
    };
    
    private final Random random;
    
    public IncidentSpawner() {
        this.random = new Random();
    }
    
    /**
     * Spawn vehicles for an incident.
     */
    public void spawnVehicles(Incident incident) {
        List<String> vehicles = new ArrayList<>();
        
        switch (incident.getType()) {
            case COLLISION:
                vehicles.addAll(spawnCollision(incident));
                break;
            case JACKKNIFE:
                vehicles.addAll(spawnJackknife(incident));
                break;
            case BREAKDOWN:
                vehicles.addAll(spawnBreakdown(incident));
                break;
            case ROLLOVER:
                vehicles.addAll(spawnRollover(incident));
                break;
        }
        
        // Add vehicles to incident
        for (String vehicle : vehicles) {
            incident.addInvolvedVehicle(vehicle);
        }
        
        logger.info("Spawned {} vehicles for {} incident at {}", 
                   vehicles.size(), incident.getType(), incident.getLocation());
    }
    
    /**
     * Spawn vehicles for a collision incident.
     */
    private List<String> spawnCollision(Incident incident) {
        List<String> vehicles = new ArrayList<>();
        Position location = incident.getLocation();
        
        // Spawn 2 vehicles at angles
        String vehicle1 = selectRandomTruck();
        String vehicle2 = random.nextBoolean() ? selectRandomTruck() : selectRandomCar();
        
        vehicles.add(vehicle1);
        vehicles.add(vehicle2);
        
        // Position based on severity
        if (incident.getSeverity() == 1) {
            // Minor: vehicles on shoulder
            logger.debug("Collision vehicles positioned on shoulder");
        } else if (incident.getSeverity() == 2) {
            // Moderate: 1 lane blocked
            logger.debug("Collision vehicles blocking 1 lane");
        } else {
            // Severe: 2+ lanes blocked
            logger.debug("Collision vehicles blocking multiple lanes");
        }
        
        return vehicles;
    }
    
    /**
     * Spawn vehicles for a jackknife incident.
     */
    private List<String> spawnJackknife(Incident incident) {
        List<String> vehicles = new ArrayList<>();
        
        // Single truck jackknifed across lanes
        String truck = selectRandomTruck();
        vehicles.add(truck);
        
        // Position based on severity
        if (incident.getSeverity() == 1) {
            logger.debug("Jackknifed truck partially on shoulder");
        } else if (incident.getSeverity() == 2) {
            logger.debug("Jackknifed truck blocking 1-2 lanes");
        } else {
            logger.debug("Jackknifed truck blocking 2-3 lanes");
        }
        
        return vehicles;
    }
    
    /**
     * Spawn vehicles for a breakdown incident.
     */
    private List<String> spawnBreakdown(Incident incident) {
        List<String> vehicles = new ArrayList<>();
        
        // Single vehicle on shoulder
        String vehicle = random.nextBoolean() ? selectRandomTruck() : selectRandomCar();
        vehicles.add(vehicle);
        
        // Always on shoulder for breakdowns
        logger.debug("Breakdown vehicle positioned on shoulder with hazards");
        
        return vehicles;
    }
    
    /**
     * Spawn vehicles for a rollover incident.
     */
    private List<String> spawnRollover(Incident incident) {
        List<String> vehicles = new ArrayList<>();
        
        // Single truck overturned
        String truck = selectRandomTruck();
        vehicles.add(truck);
        
        // Position based on severity
        if (incident.getSeverity() == 1) {
            logger.debug("Rollover truck on shoulder");
        } else if (incident.getSeverity() == 2) {
            logger.debug("Rollover truck blocking 1 lane");
        } else {
            logger.debug("Rollover truck blocking multiple lanes with debris");
        }
        
        return vehicles;
    }
    
    /**
     * Select a random truck model.
     */
    private String selectRandomTruck() {
        return TRUCK_MODELS[random.nextInt(TRUCK_MODELS.length)];
    }
    
    /**
     * Select a random car model.
     */
    private String selectRandomCar() {
        return CAR_MODELS[random.nextInt(CAR_MODELS.length)];
    }
}
