package com.ets2companion.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.Constructor;
import org.yaml.snakeyaml.error.YAMLException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Loads and parses configuration from YAML files.
 */
public class ConfigLoader {
    private static final Logger logger = LoggerFactory.getLogger(ConfigLoader.class);
    private static final String DEFAULT_CONFIG_PATH = "config.yaml";
    
    /**
     * Load configuration from the default config.yaml file.
     * @return Loaded and validated Config object
     * @throws ConfigException if configuration cannot be loaded or is invalid
     */
    public static Config load() throws ConfigException {
        return load(Paths.get(DEFAULT_CONFIG_PATH));
    }
    
    /**
     * Load configuration from a specified YAML file.
     * @param path Path to the config.yaml file
     * @return Loaded and validated Config object
     * @throws ConfigException if configuration cannot be loaded or is invalid
     */
    public static Config load(Path path) throws ConfigException {
        logger.info("Loading configuration from: {}", path.toAbsolutePath());
        
        // Check if file exists
        if (!Files.exists(path)) {
            throw new ConfigException("Configuration file not found: " + path.toAbsolutePath());
        }
        
        try (InputStream inputStream = Files.newInputStream(path)) {
            // Parse YAML using SnakeYAML
            Yaml yaml = new Yaml(new Constructor(ConfigData.class));
            ConfigData configData = yaml.load(inputStream);
            
            if (configData == null) {
                throw new ConfigException("Configuration file is empty or invalid");
            }
            
            // Convert ConfigData to Config object
            Config config = convertToConfig(configData);
            
            // Validate configuration
            config.validate();
            
            logger.info("Configuration loaded successfully");
            return config;
            
        } catch (IOException e) {
            throw new ConfigException("Failed to read configuration file: " + path, e);
        } catch (YAMLException e) {
            throw new ConfigException("Failed to parse YAML configuration: " + e.getMessage(), e);
        } catch (Exception e) {
            throw new ConfigException("Unexpected error loading configuration: " + e.getMessage(), e);
        }
    }
    
    /**
     * Convert the raw ConfigData (parsed from YAML) to a Config object.
     * This handles the nested structure and provides default values.
     */
    private static Config convertToConfig(ConfigData data) throws ConfigException {
        Config config = new Config();
        
        // Parse characters section
        if (data.characters != null) {
            config.setDispatcher(parseCharacterConfig(data.characters.get("dispatcher")));
            config.setCodriver(parseCharacterConfig(data.characters.get("codriver")));
            config.setNavigator(parseCharacterConfig(data.characters.get("navigator")));
            config.setAiDrivers(parseAIDriversConfig(data.characters.get("ai_drivers")));
        } else {
            // Set defaults if characters section is missing
            config.setDispatcher(createDefaultCharacterConfig(false));
            config.setCodriver(createDefaultCharacterConfig(false));
            config.setNavigator(createDefaultCharacterConfig(false));
            config.setAiDrivers(createDefaultAIDriversConfig(false));
        }
        
        // Parse features section
        if (data.features != null) {
            Config.FeaturesConfig features = new Config.FeaturesConfig();
            features.setAutopilot(getBoolean(data.features, "autopilot", true));
            features.setNavigation(getBoolean(data.features, "navigation", true));
            features.setCbRadio(getBoolean(data.features, "cb_radio", true));
            config.setFeatures(features);
        } else {
            config.setFeatures(createDefaultFeaturesConfig());
        }
        
        // Parse services section
        if (data.services != null) {
            Config.ServicesConfig services = new Config.ServicesConfig();
            
            // Parse Ollama config
            Map<String, Object> ollamaData = (Map<String, Object>) data.services.get("ollama");
            if (ollamaData != null) {
                Config.OllamaConfig ollama = new Config.OllamaConfig();
                ollama.setUrl(getString(ollamaData, "url", "http://localhost:11434"));
                ollama.setModel(getString(ollamaData, "model", "llama3.1:3b"));
                services.setOllama(ollama);
            } else {
                throw new ConfigException("Ollama service configuration is required");
            }
            
            // Parse Kokoro config
            Map<String, Object> kokoroData = (Map<String, Object>) data.services.get("kokoro");
            if (kokoroData != null) {
                Config.KokoroConfig kokoro = new Config.KokoroConfig();
                kokoro.setUrl(getString(kokoroData, "url", "http://localhost:8880/v1"));
                services.setKokoro(kokoro);
            } else {
                throw new ConfigException("Kokoro service configuration is required");
            }
            
            config.setServices(services);
        } else {
            throw new ConfigException("Services configuration is required");
        }
        
        // Parse telemetry section
        if (data.telemetry != null) {
            Config.TelemetryConfig telemetry = new Config.TelemetryConfig();
            telemetry.setPollRateHz(getInt(data.telemetry, "poll_rate_hz", 10));
            config.setTelemetry(telemetry);
        } else {
            config.setTelemetry(createDefaultTelemetryConfig());
        }
        
        // Parse audio section
        if (data.audio != null) {
            Config.AudioConfig audio = new Config.AudioConfig();
            audio.setVolume(getDouble(data.audio, "volume", 0.8));
            config.setAudio(audio);
        } else {
            config.setAudio(createDefaultAudioConfig());
        }
        
        return config;
    }
    
    private static Config.CharacterConfig parseCharacterConfig(Object data) {
        if (data == null) {
            return createDefaultCharacterConfig(false);
        }
        
        Map<String, Object> map = (Map<String, Object>) data;
        Config.CharacterConfig config = new Config.CharacterConfig();
        config.setEnabled(getBoolean(map, "enabled", false));
        config.setVoice(getString(map, "voice", ""));
        config.setPersonality(getString(map, "personality", ""));
        return config;
    }
    
    private static Config.AIDriversConfig parseAIDriversConfig(Object data) {
        if (data == null) {
            return createDefaultAIDriversConfig(false);
        }
        
        Map<String, Object> map = (Map<String, Object>) data;
        Config.AIDriversConfig config = new Config.AIDriversConfig();
        config.setEnabled(getBoolean(map, "enabled", false));
        config.setMaxCount(getInt(map, "max_count", 3));
        config.setVoicePool((java.util.List<String>) map.get("voice_pool"));
        return config;
    }
    
    // Helper methods to safely extract values from maps
    
    private static boolean getBoolean(Map<String, Object> map, String key, boolean defaultValue) {
        Object value = map.get(key);
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        return defaultValue;
    }
    
    private static String getString(Map<String, Object> map, String key, String defaultValue) {
        Object value = map.get(key);
        if (value instanceof String) {
            return (String) value;
        }
        return defaultValue;
    }
    
    private static int getInt(Map<String, Object> map, String key, int defaultValue) {
        Object value = map.get(key);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return defaultValue;
    }
    
    private static double getDouble(Map<String, Object> map, String key, double defaultValue) {
        Object value = map.get(key);
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        return defaultValue;
    }
    
    // Default configuration creators
    
    private static Config.CharacterConfig createDefaultCharacterConfig(boolean enabled) {
        Config.CharacterConfig config = new Config.CharacterConfig();
        config.setEnabled(enabled);
        config.setVoice("");
        config.setPersonality("");
        return config;
    }
    
    private static Config.AIDriversConfig createDefaultAIDriversConfig(boolean enabled) {
        Config.AIDriversConfig config = new Config.AIDriversConfig();
        config.setEnabled(enabled);
        config.setMaxCount(3);
        config.setVoicePool(java.util.Arrays.asList("am_adam", "am_liam", "am_eric"));
        return config;
    }
    
    private static Config.FeaturesConfig createDefaultFeaturesConfig() {
        Config.FeaturesConfig config = new Config.FeaturesConfig();
        config.setAutopilot(true);
        config.setNavigation(true);
        config.setCbRadio(true);
        return config;
    }
    
    private static Config.TelemetryConfig createDefaultTelemetryConfig() {
        Config.TelemetryConfig config = new Config.TelemetryConfig();
        config.setPollRateHz(10);
        return config;
    }
    
    private static Config.AudioConfig createDefaultAudioConfig() {
        Config.AudioConfig config = new Config.AudioConfig();
        config.setVolume(0.8);
        return config;
    }
    
    /**
     * Internal class for YAML parsing.
     * SnakeYAML will populate this structure directly from the YAML file.
     */
    public static class ConfigData {
        public Map<String, Object> characters;
        public Map<String, Object> features;
        public Map<String, Object> services;
        public Map<String, Object> telemetry;
        public Map<String, Object> audio;
    }
}
