package com.ets2companion.audio;

import javazoom.jl.decoder.JavaLayerException;
import javazoom.jl.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.*;
import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Manages audio playback queue and coordinates playback execution.
 * Uses a thread-safe queue to manage audio files and plays them sequentially.
 */
public class AudioPlayer {
    private static final Logger logger = LoggerFactory.getLogger(AudioPlayer.class);
    private static final int MAX_QUEUE_SIZE = 3;
    
    private final BlockingQueue<Path> audioQueue;
    private final ExecutorService playbackExecutor;
    private final AtomicBoolean isPlaying;
    private final AtomicBoolean isShutdown;
    private final AtomicReference<Player> currentMp3Player;
    private final AtomicReference<Clip> currentClip;
    
    public AudioPlayer() {
        this.audioQueue = new LinkedBlockingQueue<>(MAX_QUEUE_SIZE);
        this.playbackExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "AudioPlayer-Thread");
            t.setDaemon(true);
            return t;
        });
        this.isPlaying = new AtomicBoolean(false);
        this.isShutdown = new AtomicBoolean(false);
        this.currentMp3Player = new AtomicReference<>();
        this.currentClip = new AtomicReference<>();
        
        startPlaybackLoop();
    }
    
    /**
     * Starts the playback loop that continuously processes the audio queue.
     */
    private void startPlaybackLoop() {
        playbackExecutor.submit(() -> {
            logger.info("Audio playback loop started");
            
            while (!isShutdown.get()) {
                try {
                    // Wait for next audio file in queue
                    Path audioFile = audioQueue.take();
                    
                    if (audioFile != null) {
                        isPlaying.set(true);
                        playAudioFile(audioFile);
                        isPlaying.set(false);
                    }
                } catch (InterruptedException e) {
                    logger.debug("Audio playback loop interrupted");
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    logger.error("Error in audio playback loop", e);
                    isPlaying.set(false);
                }
            }
            
            logger.info("Audio playback loop stopped");
        });
    }
    
    /**
     * Plays the specified audio file.
     * Supports both MP3 (via JLayer) and WAV (via Java Sound API).
     * Automatically deletes the file after playback.
     */
    private void playAudioFile(Path audioFile) {
        logger.debug("Playing audio file: {}", audioFile);
        
        try {
            String fileName = audioFile.getFileName().toString().toLowerCase();
            
            if (fileName.endsWith(".mp3")) {
                playMp3(audioFile);
            } else if (fileName.endsWith(".wav")) {
                playWav(audioFile);
            } else {
                logger.warn("Unsupported audio format: {}", fileName);
            }
            
            // Delete the audio file after playback
            deleteAudioFile(audioFile);
            
        } catch (Exception e) {
            logger.error("Error playing audio file: {}", audioFile, e);
            // Still try to delete the file even if playback failed
            deleteAudioFile(audioFile);
        }
    }
    
    /**
     * Plays an MP3 file using JLayer.
     */
    private void playMp3(Path audioFile) throws JavaLayerException, IOException {
        try (FileInputStream fis = new FileInputStream(audioFile.toFile());
             BufferedInputStream bis = new BufferedInputStream(fis)) {
            
            Player player = new Player(bis);
            currentMp3Player.set(player);
            
            logger.debug("Starting MP3 playback: {}", audioFile.getFileName());
            player.play();
            
            currentMp3Player.set(null);
            logger.debug("Finished MP3 playback: {}", audioFile.getFileName());
        }
    }
    
    /**
     * Plays a WAV file using Java Sound API.
     */
    private void playWav(Path audioFile) throws UnsupportedAudioFileException, IOException, LineUnavailableException {
        try (AudioInputStream audioStream = AudioSystem.getAudioInputStream(audioFile.toFile())) {
            
            AudioFormat format = audioStream.getFormat();
            DataLine.Info info = new DataLine.Info(Clip.class, format);
            
            if (!AudioSystem.isLineSupported(info)) {
                logger.error("Audio line not supported for format: {}", format);
                return;
            }
            
            Clip clip = (Clip) AudioSystem.getLine(info);
            currentClip.set(clip);
            
            clip.open(audioStream);
            
            logger.debug("Starting WAV playback: {}", audioFile.getFileName());
            clip.start();
            
            // Wait for playback to complete
            while (clip.isRunning() && !isShutdown.get()) {
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            
            clip.stop();
            clip.close();
            currentClip.set(null);
            
            logger.debug("Finished WAV playback: {}", audioFile.getFileName());
        }
    }
    
    /**
     * Deletes the audio file, handling errors gracefully.
     */
    private void deleteAudioFile(Path audioFile) {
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
     * Adds an audio file to the playback queue.
     * If the queue is full, the oldest item is removed.
     * 
     * @param audioFile Path to the audio file to play
     */
    public void play(Path audioFile) {
        if (isShutdown.get()) {
            logger.warn("Cannot play audio, AudioPlayer is shutdown");
            return;
        }
        
        if (audioFile == null || !audioFile.toFile().exists()) {
            logger.error("Audio file does not exist: {}", audioFile);
            return;
        }
        
        // Try to add to queue
        boolean added = audioQueue.offer(audioFile);
        
        if (!added) {
            // Queue is full, remove oldest and add new
            logger.warn("Audio queue is full, removing oldest item");
            audioQueue.poll();
            audioQueue.offer(audioFile);
        }
        
        logger.debug("Audio file queued: {} (queue size: {})", audioFile.getFileName(), audioQueue.size());
    }
    
    /**
     * Checks if audio is currently playing.
     * 
     * @return true if audio is playing, false otherwise
     */
    public boolean isPlaying() {
        return isPlaying.get();
    }
    
    /**
     * Stops the current playback immediately.
     */
    public void stop() {
        if (isPlaying.get()) {
            logger.info("Stopping current audio playback");
            
            // Stop MP3 player if active
            Player mp3Player = currentMp3Player.get();
            if (mp3Player != null) {
                mp3Player.close();
                currentMp3Player.set(null);
            }
            
            // Stop WAV clip if active
            Clip clip = currentClip.get();
            if (clip != null && clip.isRunning()) {
                clip.stop();
                clip.close();
                currentClip.set(null);
            }
            
            isPlaying.set(false);
        }
    }
    
    /**
     * Clears all pending audio from the queue.
     */
    public void clearQueue() {
        int cleared = audioQueue.size();
        audioQueue.clear();
        logger.info("Cleared {} items from audio queue", cleared);
    }
    
    /**
     * Gets the current size of the audio queue.
     * 
     * @return number of audio files waiting to be played
     */
    public int getQueueSize() {
        return audioQueue.size();
    }
    
    /**
     * Shuts down the audio player and releases resources.
     */
    public void shutdown() {
        if (isShutdown.getAndSet(true)) {
            return; // Already shutdown
        }
        
        logger.info("Shutting down AudioPlayer");
        
        stop();
        clearQueue();
        playbackExecutor.shutdownNow();
        
        logger.info("AudioPlayer shutdown complete");
    }
}
