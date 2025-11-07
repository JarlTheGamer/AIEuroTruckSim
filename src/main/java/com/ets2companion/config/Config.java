package com.ets2companion.config;

import java.nio.file.Path;
import java.util.List;

/**
 * Configuration data class for the ETS2 AI Companion System.
 * Contains all configuration settings loaded from config.yaml.
 */
public class Config {
    
    // Character configurations
    private CharacterConfig dispatcher;
    private CharacterConfig codriver;
    private CharacterConfig navigator;
    private AIDriversConfig aiDrivers;
    
    // Feature flags
    private FeaturesConfig features;
    
    // Service configurations
    private ServicesConfig services;
    
    // Telemetry configuration
    private TelemetryConfig telemetry;
    
    // Audio configuration
    private AudioConfig audio;
    
    // Incidents configuration
    private IncidentsConfig incidents;
    
    // Constructors
    public Config() {
        // Default constructor for YAML parsing
    }
    
    /**
     * Load configuration from a YAML file.
     * @param path Path to the config.yaml file
     * @return Loaded and validated Config object
     * @throws ConfigException if configuration is invalid or cannot be loaded
     */
    public static Config load(Path path) throws ConfigException {
        return ConfigLoader.load(path);
    }
    
    /**
     * Validate the configuration.
     * @throws ConfigException if configuration is invalid
     */
    public void validate() throws ConfigException {
        // Validate required fields
        if (services == null || services.getOllama() == null) {
            throw new ConfigException("Ollama service configuration is required");
        }
        if (services.getKokoro() == null) {
            throw new ConfigException("Kokoro service configuration is required");
        }
        
        // Validate service URLs
        if (services.getOllama().getUrl() == null || services.getOllama().getUrl().isEmpty()) {
            throw new ConfigException("Ollama URL is required");
        }
        if (services.getOllama().getModel() == null || services.getOllama().getModel().isEmpty()) {
            throw new ConfigException("Ollama model is required");
        }
        if (services.getKokoro().getUrl() == null || services.getKokoro().getUrl().isEmpty()) {
            throw new ConfigException("Kokoro URL is required");
        }
        
        // Validate telemetry poll rate
        if (telemetry != null && telemetry.getPollRateHz() <= 0) {
            throw new ConfigException("Telemetry poll rate must be positive");
        }
        
        // Validate audio volume
        if (audio != null && (audio.getVolume() < 0.0 || audio.getVolume() > 1.0)) {
            throw new ConfigException("Audio volume must be between 0.0 and 1.0");
        }
        
        // Validate character configurations
        validateCharacterConfig(dispatcher, "dispatcher");
        validateCharacterConfig(codriver, "codriver");
        validateCharacterConfig(navigator, "navigator");
        
        // Validate AI drivers configuration
        if (aiDrivers != null && aiDrivers.getMaxCount() < 0) {
            throw new ConfigException("AI drivers max count must be non-negative");
        }
    }
    
    private void validateCharacterConfig(CharacterConfig config, String name) throws ConfigException {
        if (config != null && config.isEnabled()) {
            if (config.getVoice() == null || config.getVoice().isEmpty()) {
                throw new ConfigException(name + " voice profile is required when character is enabled");
            }
            if (config.getPersonality() == null || config.getPersonality().isEmpty()) {
                throw new ConfigException(name + " personality is required when character is enabled");
            }
        }
    }
    
    // Getters and setters
    public CharacterConfig getDispatcher() {
        return dispatcher;
    }
    
    public void setDispatcher(CharacterConfig dispatcher) {
        this.dispatcher = dispatcher;
    }
    
    public CharacterConfig getCodriver() {
        return codriver;
    }
    
    public void setCodriver(CharacterConfig codriver) {
        this.codriver = codriver;
    }
    
    public CharacterConfig getNavigator() {
        return navigator;
    }
    
    public void setNavigator(CharacterConfig navigator) {
        this.navigator = navigator;
    }
    
    public AIDriversConfig getAiDrivers() {
        return aiDrivers;
    }
    
    public void setAiDrivers(AIDriversConfig aiDrivers) {
        this.aiDrivers = aiDrivers;
    }
    
    public FeaturesConfig getFeatures() {
        return features;
    }
    
    public void setFeatures(FeaturesConfig features) {
        this.features = features;
    }
    
    public ServicesConfig getServices() {
        return services;
    }
    
    public void setServices(ServicesConfig services) {
        this.services = services;
    }
    
    public TelemetryConfig getTelemetry() {
        return telemetry;
    }
    
    public void setTelemetry(TelemetryConfig telemetry) {
        this.telemetry = telemetry;
    }
    
    public AudioConfig getAudio() {
        return audio;
    }
    
    public void setAudio(AudioConfig audio) {
        this.audio = audio;
    }
    
    public IncidentsConfig getIncidents() {
        return incidents;
    }
    
    public void setIncidents(IncidentsConfig incidents) {
        this.incidents = incidents;
    }
    
    // Nested configuration classes
    
    /**
     * Character configuration (dispatcher, codriver, navigator).
     */
    public static class CharacterConfig {
        private boolean enabled;
        private String voice;
        private String personality;
        
        public CharacterConfig() {}
        
        public boolean isEnabled() {
            return enabled;
        }
        
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
        
        public String getVoice() {
            return voice;
        }
        
        public void setVoice(String voice) {
            this.voice = voice;
        }
        
        public String getPersonality() {
            return personality;
        }
        
        public void setPersonality(String personality) {
            this.personality = personality;
        }
    }
    
    /**
     * AI drivers configuration.
     */
    public static class AIDriversConfig {
        private boolean enabled;
        private int maxCount;
        private List<String> voicePool;
        
        public AIDriversConfig() {}
        
        public boolean isEnabled() {
            return enabled;
        }
        
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
        
        public int getMaxCount() {
            return maxCount;
        }
        
        public void setMaxCount(int maxCount) {
            this.maxCount = maxCount;
        }
        
        public List<String> getVoicePool() {
            return voicePool;
        }
        
        public void setVoicePool(List<String> voicePool) {
            this.voicePool = voicePool;
        }
    }
    
    /**
     * Features configuration.
     */
    public static class FeaturesConfig {
        private boolean autopilot;
        private boolean navigation;
        private boolean cbRadio;
        
        public FeaturesConfig() {}
        
        public boolean isAutopilot() {
            return autopilot;
        }
        
        public void setAutopilot(boolean autopilot) {
            this.autopilot = autopilot;
        }
        
        public boolean isNavigation() {
            return navigation;
        }
        
        public void setNavigation(boolean navigation) {
            this.navigation = navigation;
        }
        
        public boolean isCbRadio() {
            return cbRadio;
        }
        
        public void setCbRadio(boolean cbRadio) {
            this.cbRadio = cbRadio;
        }
    }
    
    /**
     * Services configuration.
     */
    public static class ServicesConfig {
        private OllamaConfig ollama;
        private KokoroConfig kokoro;
        
        public ServicesConfig() {}
        
        public OllamaConfig getOllama() {
            return ollama;
        }
        
        public void setOllama(OllamaConfig ollama) {
            this.ollama = ollama;
        }
        
        public KokoroConfig getKokoro() {
            return kokoro;
        }
        
        public void setKokoro(KokoroConfig kokoro) {
            this.kokoro = kokoro;
        }
    }
    
    /**
     * Ollama service configuration.
     */
    public static class OllamaConfig {
        private String url;
        private String model;
        
        public OllamaConfig() {}
        
        public String getUrl() {
            return url;
        }
        
        public void setUrl(String url) {
            this.url = url;
        }
        
        public String getModel() {
            return model;
        }
        
        public void setModel(String model) {
            this.model = model;
        }
    }
    
    /**
     * Kokoro TTS service configuration.
     */
    public static class KokoroConfig {
        private String url;
        
        public KokoroConfig() {}
        
        public String getUrl() {
            return url;
        }
        
        public void setUrl(String url) {
            this.url = url;
        }
    }
    
    /**
     * Telemetry configuration.
     */
    public static class TelemetryConfig {
        private int pollRateHz;
        
        public TelemetryConfig() {}
        
        public int getPollRateHz() {
            return pollRateHz;
        }
        
        public void setPollRateHz(int pollRateHz) {
            this.pollRateHz = pollRateHz;
        }
    }
    
    /**
     * Audio configuration.
     */
    public static class AudioConfig {
        private double volume;
        
        public AudioConfig() {}
        
        public double getVolume() {
            return volume;
        }
        
        public void setVolume(double volume) {
            this.volume = volume;
        }
    }
    
    /**
     * Incidents configuration.
     */
    public static class IncidentsConfig {
        private boolean enabled;
        private double frequencyPerHour;
        private TypeDistribution types;
        private SeverityDistribution severityDistribution;
        
        public IncidentsConfig() {}
        
        public boolean isEnabled() {
            return enabled;
        }
        
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
        
        public double getFrequencyPerHour() {
            return frequencyPerHour;
        }
        
        public void setFrequencyPerHour(double frequencyPerHour) {
            this.frequencyPerHour = frequencyPerHour;
        }
        
        public TypeDistribution getTypes() {
            return types;
        }
        
        public void setTypes(TypeDistribution types) {
            this.types = types;
        }
        
        public SeverityDistribution getSeverityDistribution() {
            return severityDistribution;
        }
        
        public void setSeverityDistribution(SeverityDistribution severityDistribution) {
            this.severityDistribution = severityDistribution;
        }
        
        /**
         * Type distribution for incidents.
         */
        public static class TypeDistribution {
            private double collision;
            private double jackknife;
            private double breakdown;
            private double rollover;
            
            public TypeDistribution() {}
            
            public double getCollision() {
                return collision;
            }
            
            public void setCollision(double collision) {
                this.collision = collision;
            }
            
            public double getJackknife() {
                return jackknife;
            }
            
            public void setJackknife(double jackknife) {
                this.jackknife = jackknife;
            }
            
            public double getBreakdown() {
                return breakdown;
            }
            
            public void setBreakdown(double breakdown) {
                this.breakdown = breakdown;
            }
            
            public double getRollover() {
                return rollover;
            }
            
            public void setRollover(double rollover) {
                this.rollover = rollover;
            }
        }
        
        /**
         * Severity distribution for incidents.
         */
        public static class SeverityDistribution {
            private double minor;
            private double moderate;
            private double severe;
            
            public SeverityDistribution() {}
            
            public double getMinor() {
                return minor;
            }
            
            public void setMinor(double minor) {
                this.minor = minor;
            }
            
            public double getModerate() {
                return moderate;
            }
            
            public void setModerate(double moderate) {
                this.moderate = moderate;
            }
            
            public double getSevere() {
                return severe;
            }
            
            public void setSevere(double severe) {
                this.severe = severe;
            }
        }
    }
}
