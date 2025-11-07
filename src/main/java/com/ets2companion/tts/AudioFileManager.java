package com.ets2companion.tts;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Manages temporary audio files with automatic cleanup.
 */
public class AudioFileManager {
    
    private static final Logger logger = LoggerFactory.getLogger(AudioFileManager.class);
    private static final long CLEANUP_INTERVAL_MINUTES = 30;
    private static final long FILE_MAX_AGE_HOURS = 1;
    
    private final Path tempDirectory;
    private final ScheduledExecutorService cleanupScheduler;
    
    /**
     * Create a new AudioFileManager.
     * 
     * @param tempDirectory Directory for temporary audio files
     */
    public AudioFileManager(Path tempDirectory) {
        this.tempDirectory = tempDirectory;
        this.cleanupScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "audio-cleanup");
            thread.setDaemon(true);
            return thread;
        });
        
        // Ensure temp directory exists
        try {
            Files.createDirectories(tempDirectory);
        } catch (IOException e) {
            logger.error("Failed to create temp directory: {}", tempDirectory, e);
        }
        
        // Schedule periodic cleanup
        cleanupScheduler.scheduleAtFixedRate(
                this::cleanupOldFiles,
                CLEANUP_INTERVAL_MINUTES,
                CLEANUP_INTERVAL_MINUTES,
                TimeUnit.MINUTES
        );
        
        logger.info("AudioFileManager initialized with temp directory: {}", tempDirectory);
    }
    
    /**
     * Clean up audio files older than the configured age.
     */
    public void cleanupOldFiles() {
        logger.debug("Starting cleanup of old audio files");
        
        int deletedCount = 0;
        long cutoffTime = Instant.now().minusSeconds(FILE_MAX_AGE_HOURS * 3600).toEpochMilli();
        
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(tempDirectory, "*.mp3")) {
            for (Path file : stream) {
                try {
                    FileTime lastModified = Files.getLastModifiedTime(file);
                    if (lastModified.toMillis() < cutoffTime) {
                        Files.delete(file);
                        deletedCount++;
                        logger.debug("Deleted old audio file: {}", file.getFileName());
                    }
                } catch (IOException e) {
                    logger.warn("Failed to delete audio file: {}", file, e);
                }
            }
        } catch (IOException e) {
            logger.error("Failed to list audio files for cleanup", e);
        }
        
        if (deletedCount > 0) {
            logger.info("Cleaned up {} old audio files", deletedCount);
        }
    }
    
    /**
     * Delete a specific audio file.
     * 
     * @param audioFile Path to the audio file to delete
     */
    public void deleteFile(Path audioFile) {
        try {
            if (Files.exists(audioFile)) {
                Files.delete(audioFile);
                logger.debug("Deleted audio file: {}", audioFile.getFileName());
            }
        } catch (IOException e) {
            logger.warn("Failed to delete audio file: {}", audioFile, e);
        }
    }
    
    /**
     * Get the temp directory path.
     * 
     * @return Path to temp directory
     */
    public Path getTempDirectory() {
        return tempDirectory;
    }
    
    /**
     * Shutdown the cleanup scheduler.
     */
    public void shutdown() {
        logger.info("Shutting down AudioFileManager");
        cleanupScheduler.shutdown();
        try {
            if (!cleanupScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                cleanupScheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            cleanupScheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
