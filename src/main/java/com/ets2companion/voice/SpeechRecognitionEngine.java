package com.ets2companion.voice;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.entity.ByteArrayEntity;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.io.entity.MultipartEntityBuilder;
import org.apache.hc.core5.util.Timeout;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Speech recognition engine that interfaces with local Whisper API.
 * Supports OpenAI-compatible Whisper endpoints (faster-whisper-server, whisper.cpp).
 */
public class SpeechRecognitionEngine {
    private static final Logger logger = LoggerFactory.getLogger(SpeechRecognitionEngine.class);
    
    private final String baseUrl;
    private final String model;
    private final CloseableHttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final int timeoutSeconds;
    
    public SpeechRecognitionEngine(String baseUrl, String model) {
        this.baseUrl = baseUrl;
        this.model = model;
        this.timeoutSeconds = 10;
        this.httpClient = HttpClients.createDefault();
        this.objectMapper = new ObjectMapper();
    }
    
    /**
     * Transcribe audio data to text using local Whisper API.
     * @param audioData Raw audio bytes (16kHz, 16-bit, mono)
     * @param audioFormat The audio format of the input data
     * @return Transcribed text, or null if transcription fails
     */
    public String transcribe(byte[] audioData, AudioFormat audioFormat) {
        if (audioData == null || audioData.length == 0) {
            logger.warn("No audio data to transcribe");
            return null;
        }
        
        try {
            // Convert raw audio to WAV format
            byte[] wavData = convertToWav(audioData, audioFormat);
            
            // Build multipart request (OpenAI-compatible format)
            HttpPost request = new HttpPost(baseUrl + "/audio/transcriptions");
            request.setConfig(org.apache.hc.client5.http.config.RequestConfig.custom()
                .setResponseTimeout(Timeout.ofSeconds(timeoutSeconds))
                .build());
            
            MultipartEntityBuilder builder = MultipartEntityBuilder.create();
            builder.addBinaryBody("file", wavData, ContentType.create("audio/wav"), "audio.wav");
            builder.addTextBody("model", model);
            builder.addTextBody("response_format", "json");
            
            request.setEntity(builder.build());
            
            logger.debug("Sending transcription request to {}", baseUrl);
            
            try (CloseableHttpResponse response = httpClient.execute(request)) {
                int statusCode = response.getCode();
                String responseBody = EntityUtils.toString(response.getEntity());
                
                if (statusCode == 200) {
                    JsonNode jsonResponse = objectMapper.readTree(responseBody);
                    String text = jsonResponse.get("text").asText();
                    
                    logger.info("Transcription successful: '{}'", text);
                    return text.trim();
                    
                } else {
                    logger.error("Transcription failed with status {}: {}", statusCode, responseBody);
                    return null;
                }
            }
            
        } catch (IOException e) {
            logger.error("Error during transcription", e);
            return null;
        }
    }
    
    /**
     * Check if the Whisper service is available.
     */
    public boolean isAvailable() {
        try {
            HttpPost request = new HttpPost(baseUrl + "/audio/transcriptions");
            request.setConfig(org.apache.hc.client5.http.config.RequestConfig.custom()
                .setResponseTimeout(Timeout.ofSeconds(2))
                .build());
            
            // Send minimal request to check connectivity
            MultipartEntityBuilder builder = MultipartEntityBuilder.create();
            builder.addBinaryBody("file", new byte[0], ContentType.create("audio/wav"), "test.wav");
            builder.addTextBody("model", model);
            request.setEntity(builder.build());
            
            try (CloseableHttpResponse response = httpClient.execute(request)) {
                // Any response (even error) means service is reachable
                return true;
            }
            
        } catch (Exception e) {
            logger.debug("Whisper service not available: {}", e.getMessage());
            return false;
        }
    }
    
    /**
     * Convert raw audio data to WAV format.
     */
    private byte[] convertToWav(byte[] audioData, AudioFormat format) throws IOException {
        ByteArrayInputStream bais = new ByteArrayInputStream(audioData);
        AudioInputStream audioInputStream = new AudioInputStream(bais, format, audioData.length / format.getFrameSize());
        
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        AudioSystem.write(audioInputStream, AudioFileFormat.Type.WAVE, baos);
        
        return baos.toByteArray();
    }
    
    /**
     * Close the HTTP client.
     */
    public void close() {
        try {
            httpClient.close();
        } catch (IOException e) {
            logger.warn("Error closing HTTP client", e);
        }
    }
}
