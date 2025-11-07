package com.ets2companion.characters;

import com.ets2companion.events.EventType;
import com.ets2companion.events.GameEvent;
import com.ets2companion.telemetry.models.TelemetryData;

/**
 * Dispatcher character that handles job-related events.
 * Provides job assignments, performance feedback, and delivery updates.
 */
public class Dispatcher extends Character {
    
    private static final long DEFAULT_COOLDOWN_MS = 8000; // 8 seconds

    /**
     * Create a new Dispatcher character.
     * 
     * @param name Dispatcher name
     * @param voiceProfile Voice profile (default: "af_sky")
     * @param personality Personality description
     * @param enabled Whether dispatcher is enabled
     */
    public Dispatcher(String name, String voiceProfile, String personality, boolean enabled) {
        super(name, voiceProfile, personality, enabled, DEFAULT_COOLDOWN_MS);
    }

    @Override
    public boolean shouldRespond(GameEvent event) {
        if (!enabled) {
            return false;
        }
        
        EventType type = event.getType();
        return type == EventType.JOB_ACCEPTED || 
               type == EventType.JOB_COMPLETED || 
               type == EventType.JOB_LATE;
    }

    @Override
    public String getPrompt(GameEvent event, TelemetryData context) {
        EventType type = event.getType();
        
        switch (type) {
            case JOB_ACCEPTED:
                return buildJobAcceptedPrompt(event, context);
            case JOB_COMPLETED:
                return buildJobCompletedPrompt(event, context);
            case JOB_LATE:
                return buildJobLatePrompt(event, context);
            default:
                return "";
        }
    }

    private String buildJobAcceptedPrompt(GameEvent event, TelemetryData context) {
        String destination = context.getJobDestination();
        int income = context.getJobIncome();
        
        return String.format(
            "The driver just accepted a new delivery job to %s for $%d. " +
            "Announce the job details briefly and professionally.",
            destination != null ? destination : "the destination",
            income
        );
    }

    private String buildJobCompletedPrompt(GameEvent event, TelemetryData context) {
        float damage = context.getDamage();
        boolean onTime = !event.hasContext("late") || !(boolean) event.getContextValue("late");
        
        String damageDesc;
        if (damage < 1.0f) {
            damageDesc = "no damage";
        } else if (damage < 5.0f) {
            damageDesc = "minimal damage";
        } else if (damage < 15.0f) {
            damageDesc = "some damage";
        } else {
            damageDesc = "significant damage";
        }
        
        return String.format(
            "The driver completed the delivery with %s (%.1f%%). " +
            "Delivery was %s. Provide brief feedback on the performance.",
            damageDesc, damage, onTime ? "on time" : "late"
        );
    }

    private String buildJobLatePrompt(GameEvent event, TelemetryData context) {
        long deadline = context.getJobDeadline();
        long now = System.currentTimeMillis();
        long minutesLate = (now - deadline) / 60000;
        
        return String.format(
            "The driver is running late for the delivery by approximately %d minutes. " +
            "Express concern about the delay briefly.",
            minutesLate
        );
    }
}
