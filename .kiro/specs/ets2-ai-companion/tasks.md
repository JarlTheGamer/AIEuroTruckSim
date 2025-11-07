# Implementation Plan

- [x] 1. Set up project structure and core dependencies





  - Create Maven project with proper directory structure
  - Add dependencies: JNA, Jackson, SnakeYAML, HttpClient5, JLayer, SLF4J
  - Create Main.java entry point with basic application lifecycle
  - Set up logging configuration (logback.xml)
  - _Requirements: 7.1_

- [x] 2. Implement telemetry data models and shared memory reader




  - [x] 2.1 Create telemetry data model classes


    - Write Position, Rotation, TelemetryData classes with proper fields
    - Add getters/setters and constructors
    - _Requirements: 3.1, 3.2_
  
  - [x] 2.2 Implement SharedMemoryReader using JNA


    - Create JNA interface for Windows shared memory access
    - Implement openSharedMemory() to connect to "Local\\SCSTelemetry"
    - Parse binary telemetry data structure into TelemetryData objects
    - Handle memory mapping and data reading
    - _Requirements: 3.1_
  


  - [x] 2.3 Implement TelemetryMonitor with polling loop





    - Create ScheduledExecutorService for 10Hz polling (100ms intervals)
    - Implement connect(), poll(), isGameRunning(), disconnect() methods
    - Cache previous telemetry state for event detection
    - Handle connection failures and automatic reconnection
    - _Requirements: 3.1, 3.2, 7.5_


- [x] 3. Implement event detection system



  - [x] 3.1 Create GameEvent and EventType classes


    - Define EventType enum with all event types (COLLISION, SPEEDING, etc.)
    - Create GameEvent class with type, timestamp, and context map
    - _Requirements: 3.3, 3.4, 3.5_
  
  - [x] 3.2 Implement EventDetector logic


    - Write detectEvents() method to compare telemetry snapshots
    - Detect collision events (damage increase)
    - Detect speeding events (speed > speed_limit)
    - Detect job status changes (JOB_ACCEPTED, JOB_COMPLETED, JOB_LATE)
    - Detect idle driving (no events for extended period)
    - Ensure detection happens within 500ms of telemetry change
    - _Requirements: 3.3, 3.4, 3.5_

- [x] 4. Implement configuration system



  - [x] 4.1 Create Config data class


    - Define all configuration fields (character settings, service URLs, etc.)
    - Add validation for required fields
    - _Requirements: 4.1, 4.2, 4.3, 4.5_
  
  - [x] 4.2 Implement ConfigLoader with YAML parsing


    - Use SnakeYAML to parse config.yaml
    - Implement Config.load() static method
    - Handle missing or invalid configuration gracefully
    - _Requirements: 4.5_
  
  - [x] 4.3 Create default config.yaml template



    - Define all character configurations (dispatcher, codriver, navigator, ai_drivers)
    - Set voice profiles (af_sky, af_bella, am_michael, am_adam, am_liam, am_eric)
    - Configure service URLs (Ollama, Kokoro)
    - _Requirements: 4.1, 4.2, 4.3_

- [x] 5. Implement dialogue generation with Ollama







  - [x] 5.1 Create DialogueGenerator HTTP client


    - Implement HTTP client using HttpClient5
    - Create generate() method to send prompts to Ollama API
    - Set model to "llama3.1:3b" and base URL to "http://localhost:11434"
    - Implement isAvailable() to check Ollama connectivity
    - Add 5-second timeout for requests
    - _Requirements: 6.1, 8.1, 8.2, 8.4_
  
  - [x] 5.2 Implement prompt engineering


    - Create system prompts for each character personality
    - Build user prompts with event context and telemetry data
    - Keep prompts concise (< 200 tokens)
    - Request short responses (1-2 sentences, max_tokens=50)
    - _Requirements: 6.2, 6.4_
  
  - [x] 5.3 Add conversation history management


    - Maintain last 5 exchanges per character
    - Include history in dialogue generation context
    - _Requirements: 6.3_
  
  - [x] 5.4 Implement error handling and fallback


    - Handle Ollama unavailable at startup with retry logic (every 30 seconds)
    - Fall back to pre-defined responses on timeout
    - Log errors and continue operation
    - _Requirements: 8.3_

- [x] 6. Implement TTS engine with Kokoro




  - [x] 6.1 Create TTSEngine HTTP client


    - Implement HTTP client for Kokoro OpenAI-compatible API
    - Create synthesize() method to send text and voice profile
    - Send POST to "http://localhost:8880/v1/audio/speech"
    - Save audio stream to temp directory with UUID-based filenames
    - Implement isAvailable() to check Kokoro connectivity
    - _Requirements: 5.1, 5.2, 5.3_
  

  - [x] 6.2 Implement audio file management

    - Create temp directory for audio files
    - Generate unique filenames using UUID
    - Implement scheduled cleanup task for files older than 1 hour
    - _Requirements: 5.3_
  

  - [x] 6.3 Add error handling

    - Handle Kokoro unavailable gracefully
    - Log errors and continue without audio
    - Optionally display text in console when TTS fails
    - _Requirements: 5.5_

- [x] 7. Implement audio playback system




  - [x] 7.1 Create AudioPlayer with queue management


    - Use BlockingQueue for thread-safe audio queueing
    - Implement play(), isPlaying(), stop(), clearQueue() methods
    - Use ExecutorService for non-blocking playback
    - Limit queue size to 3 items
    - _Requirements: 1.5, 6.5, 7.4_
  
  - [x] 7.2 Implement audio playback using Java Sound API


    - Use javax.sound.sampled for audio playback
    - Add JLayer library for MP3 support
    - Auto-delete audio files after playback
    - Handle audio device errors gracefully
    - _Requirements: 1.5, 5.4_

- [x] 8. Implement character system




  - [x] 8.1 Create Character abstract base class


    - Define name, voiceProfile, personality, enabled, lastSpoke fields
    - Implement abstract shouldRespond() and getPrompt() methods
    - Add canSpeak() logic with cooldown period (5-10 seconds)
    - _Requirements: 1.4, 2.4, 6.4, 6.5_
  
  - [x] 8.2 Implement Dispatcher character


    - Extend Character class
    - Implement shouldRespond() for job-related events (JOB_ACCEPTED, JOB_COMPLETED, JOB_LATE)
    - Create prompts for job announcements and performance feedback
    - Set voice to "af_sky" and personality to "gruff, professional, occasionally sarcastic"
    - _Requirements: 1.1, 1.2, 1.3_
  
  - [x] 8.3 Implement CoDriver character


    - Extend Character class
    - Implement shouldRespond() for driving events (COLLISION, SPEEDING, IDLE_DRIVING)
    - Create prompts for collision reactions, speeding warnings, and casual conversation
    - Set voice to "af_bella" and personality to "friendly, chatty, safety-conscious"
    - Randomize commentary timing for natural feel
    - _Requirements: 2.1, 2.2, 2.3, 2.5_
  
  - [x] 8.4 Implement Navigator character


    - Extend Character class
    - Implement shouldRespond() for navigation events (NAVIGATION_TURN)
    - Create prompts for turn-by-turn instructions
    - Set voice to "am_michael" and personality to "calm, clear, professional GPS voice"
    - _Requirements: 10.1_
  
  - [x] 8.5 Implement AIDriver character


    - Extend Character class
    - Add truckId, position, route fields
    - Implement shouldRespond() for proximity events (AI_DRIVER_NEARBY, AI_DRIVER_PASSING)
    - Create prompts for CB radio chatter
    - Assign voice from pool (am_adam, am_liam, am_eric) at spawn
    - _Requirements: 9.3, 9.4, 9.5_
  
  - [x] 8.6 Implement CharacterManager


    - Create handleEvent() to route events to appropriate characters
    - Implement priority system: Navigator > Dispatcher > CoDriver > AIDriver
    - Prevent overlapping dialogue with canSpeak() checks
    - Respect character enabled/disabled configuration
    - _Requirements: 4.4, 6.5_

- [x] 9. Implement navigation system




  - [x] 9.1 Create Route and Waypoint data models


    - Define Route class with waypoints list, totalDistance, estimatedTime
    - Define Waypoint class with position, instruction, distanceFromPrev
    - _Requirements: 10.2_
  
  - [x] 9.2 Implement basic pathfinding


    - Create AStarPathfinder class with A* algorithm
    - Use simplified road network (can start with straight-line paths)
    - Calculate route from origin to destination
    - _Requirements: 10.2_
  
  - [x] 9.3 Implement NavigationSystem


    - Create calculateRoute() method using pathfinder
    - Implement getNextInstruction() to generate turn-by-turn directions
    - Announce instructions 500m before action required
    - Implement isOffRoute() detection
    - Generate rerouting instructions when player goes off-route
    - Announce arrival information when approaching destination
    - _Requirements: 10.2, 10.3, 10.4, 10.5_

- [x] 10. Implement AI driver management




  - [x] 10.1 Create AIDriverManager


    - Implement spawnDrivers() to create 2-3 AI drivers within 5km
    - Generate unique names and personalities for each driver
    - Assign voice from pool (am_adam, am_liam, am_eric) at spawn
    - Implement getNearbyDrivers() using proximity detection (500m radius)
    - Implement update() to manage driver lifecycle (spawn/despawn)
    - Despawn drivers when > 10km away
    - _Requirements: 9.1, 9.2, 9.3, 9.5_
  

  - [x] 10.2 Implement ProximityDetector


    - Calculate distance between player and AI drivers
    - Detect passing events (overtaking or being overtaken)
    - Generate AI_DRIVER_NEARBY and AI_DRIVER_PASSING events
    - _Requirements: 9.2, 9.6_
  
  - [x] 10.3 Implement CB radio chatter


    - Generate random chatter every 5-10 minutes
    - Create conversation topics (road conditions, traffic, weather, trucking stories)
    - Trigger chatter when passing or at rest stops
    - _Requirements: 9.4, 9.6_

- [x] 11. Implement speech recognition and voice input system




  - [x] 11.1 Create AudioCapture for microphone input


    - Use javax.sound.sampled.TargetDataLine for microphone access
    - Implement startCapture(), stopCapture(), getAudioData() methods
    - Capture audio in 16kHz, 16-bit, mono format
    - Buffer audio data in memory during recording
    - _Requirements: 11.1_
  

  - [x] 11.2 Implement SpeechRecognitionEngine HTTP client

    - Create HTTP client for Whisper API (OpenAI-compatible)
    - Implement transcribe() method to send audio data
    - Support WAV or MP3 audio format
    - Set base URL to "http://localhost:8000/v1" (configurable)
    - Add 10-second timeout for transcription requests
    - Implement isAvailable() to check service connectivity
    - _Requirements: 11.2, 11.3_
  

  - [x] 11.3 Implement PushToTalkHandler

    - Use JNativeHook library for global hotkey detection
    - Monitor configured hotkey (default: Right Ctrl)
    - Trigger audio capture when key pressed
    - Stop capture when key released
    - _Requirements: 11.4_
  

  - [x] 11.4 Implement VoiceActivityDetector

    - Calculate audio energy (RMS) in 100ms windows
    - Compare energy to configurable threshold (default: -30 dB)
    - Detect speech start: energy > threshold for 3 consecutive windows
    - Detect speech end: energy < threshold for 10 consecutive windows
    - Auto-calibrate threshold based on ambient noise
    - _Requirements: 11.5_
  

  - [x] 11.5 Implement ConversationRouter

    - Create determineTarget() to route voice input to appropriate character
    - Route to nearest AI driver if within 500m
    - Route to co-driver by default if no nearby drivers
    - Route to navigator if navigation is active
    - _Requirements: 11.6, 11.7_
  
  - [x] 11.6 Implement VoiceInputManager


    - Coordinate voice input flow: activation → capture → transcription → routing
    - Support both push-to-talk and voice activation modes
    - Implement enablePushToTalk() and enableVoiceActivation() methods
    - Provide visual/audio feedback when listening (optional beep)
    - Queue voice inputs if character is already speaking
    - Handle transcription errors gracefully (retry or skip)
    - _Requirements: 11.1, 11.2, 11.3, 11.4, 11.5, 11.8_
  
  - [x] 11.7 Integrate voice input with dialogue system


    - Pass transcribed text to CharacterManager as PLAYER_SPEECH_INPUT event
    - Add player input to conversation history
    - Generate character response using DialogueGenerator
    - Maintain conversation context (last 5 exchanges)
    - Clear context after 5 minutes of inactivity
    - _Requirements: 11.3_

- [x] 12. Implement traffic jam system




  - [x] 12.1 Create TrafficJam data model


    - Define TrafficJam class with id, location, type, severity, startTime, duration
    - Create TrafficJamType enum (ACCIDENT, CONSTRUCTION, RUSH_HOUR, RANDOM)
    - Add list of spawned AI drivers
    - _Requirements: 12.2, 12.6_
  
  - [x] 12.2 Implement CongestionDetector


    - Create isInCongestion() to detect when player speed < 20 km/h on highways
    - Require congestion for 30 seconds before triggering event
    - Implement estimateSeverity() based on speed and speed limit
    - Only detect on highways (speed limit > 80 km/h)
    - _Requirements: 12.1_
  
  - [x] 12.3 Implement TrafficSpawner


    - Calculate truck count based on severity (severity * 3, range 3-15 trucks)
    - Position trucks 50-200m ahead of player
    - Distribute trucks across available lanes
    - Set truck spacing to 10-30m between vehicles
    - Set truck speeds to 0-15 km/h (some stopped, some crawling)
    - _Requirements: 12.2_
  
  - [x] 12.4 Implement TrafficManager


    - Create createTrafficJam() to spawn traffic events
    - Implement update() to manage active traffic jams
    - Generate TRAFFIC_JAM_ENTERED event when player enters congestion
    - Generate TRAFFIC_JAM_CLEARED event when traffic starts moving
    - Gradually despawn trucks as player passes and traffic clears
    - Set jam duration to 2-10 minutes based on type
    - _Requirements: 12.1, 12.2, 12.3, 12.4, 12.5_
  
  - [x] 12.5 Add CB radio chatter for traffic jams


    - Generate dialogue from 3-5 different AI drivers in the jam
    - Stagger dialogue timing (not all at once)
    - Include varied personalities (patient, frustrated, informative)
    - Example dialogue: "Looks like we got a backup here", "Been sitting here for 10 minutes"
    - _Requirements: 12.3, 12.7_
  

  - [x] 12.6 Add co-driver traffic commentary

    - Generate co-driver dialogue within 30 seconds of entering traffic
    - Comment on traffic situation and estimated delay
    - _Requirements: 12.4_

- [x] 13. Implement crash and incident system




  - [x] 13.1 Create Incident data model


    - Define Incident class with id, location, type, severity, timestamp
    - Create IncidentType enum (COLLISION, JACKKNIFE, BREAKDOWN, ROLLOVER)
    - Add fields for causesTrafficJam, announced, playerPassed
    - _Requirements: 13.1, 13.8_
  
  - [x] 13.2 Implement random incident generation


    - Check every 5 minutes if incident should spawn
    - Use configurable frequency (default: 2 per hour)
    - Generate incidents 2-10 km ahead on player's route
    - Select random type based on distribution (collision 40%, jackknife 30%, breakdown 20%, rollover 10%)
    - Select random severity (minor 50%, moderate 30%, severe 20%)
    - _Requirements: 13.1_
  
  - [x] 13.3 Implement IncidentSpawner


    - Spawn 1-3 vehicles at incident location based on type
    - Position vehicles realistically (crashed angles, jackknifed across lanes, etc.)
    - Place minor incidents on shoulder, moderate/severe in lanes
    - _Requirements: 13.3_
  
  - [x] 13.4 Implement IncidentNotifier for CB announcements


    - Announce incident via CB radio when player is 5 km away
    - Repeat announcement at 2 km if not yet passed
    - Generate varied announcements from different AI drivers
    - Example: "Heads up, there's a jackknifed truck at mile marker 42"
    - Mark incident as announced after first notification
    - _Requirements: 13.2_
  
  - [x] 13.5 Implement IncidentManager


    - Create createIncident() to spawn incident events
    - Implement update() to manage active incidents
    - Generate CRASH_AHEAD event when incident is announced
    - Generate CRASH_SCENE_APPROACHED event when player within 1 km
    - Track when player passes incident (mark playerPassed)
    - Clear incident 2 km after player passes (despawn vehicles)
    - Limit active incidents to 3 maximum
    - _Requirements: 13.1, 13.2, 13.3, 13.7_
  
  - [x] 13.6 Integrate incidents with traffic system


    - Trigger traffic jam for moderate/severe incidents (severity 2-3)
    - Pass incident location to TrafficManager
    - Create traffic jam with appropriate severity
    - _Requirements: 13.5_
  
  - [x] 13.7 Add co-driver incident commentary


    - Generate co-driver dialogue when approaching crash scene
    - React to visible incidents as player drives by
    - _Requirements: 13.4_
  
  - [x] 13.8 Integrate incidents with navigation


    - Navigator announces incidents ahead
    - Suggest lane changes for incidents blocking lanes
    - Update ETA based on expected delays
    - Offer reroute suggestions for severe blockages
    - _Requirements: 13.6_

- [x] 14. Implement autopilot system




  - [x] 14.1 Create PIDController class


    - Implement PID algorithm for smooth control
    - Create separate instances for steering and speed control
    - _Requirements: 2.6, 2.7_
  
  - [x] 14.2 Implement TruckController


    - Use SCS SDK input injection to control steering, throttle, brake
    - Send control commands to game via shared memory or input simulation
    - _Requirements: 2.6, 2.7_
  
  - [x] 14.3 Implement AutopilotController


    - Create enable(), disable(), isActive() methods
    - Implement update() to calculate control inputs based on route
    - Use PID controllers for steering and speed
    - Obey speed limits and traffic rules
    - Disable on player input detection
    - _Requirements: 2.6, 2.7_
  
  - [x] 14.4 Add autopilot commentary



    - Generate co-driver dialogue when autopilot is active
    - Comment on route and driving conditions
    - _Requirements: 2.8_

- [x] 15. Integrate all components in Main.java




  - [x] 15.1 Wire up application lifecycle


    - Load configuration at startup
    - Initialize all components (TelemetryMonitor, EventDetector, CharacterManager, VoiceInputManager, TrafficManager, IncidentManager, etc.)
    - Start telemetry polling loop
    - Connect to Ollama, Kokoro, and Whisper services
    - Initialize voice input system if enabled
    - _Requirements: 4.5, 7.1, 8.1, 8.2_
  
  - [x] 15.2 Implement main event loop


    - Poll telemetry data at 10Hz
    - Detect events using EventDetector (including traffic and incident events)
    - Update TrafficManager and IncidentManager
    - Route events to CharacterManager
    - Process voice input events from VoiceInputManager
    - Generate dialogue using DialogueGenerator
    - Synthesize speech using TTSEngine
    - Play audio using AudioPlayer
    - _Requirements: 3.2, 6.1, 6.2, 8.4, 8.5_
  
  - [x] 15.3 Add graceful shutdown


    - Detect ETS2 exit
    - Stop all threads and executors (including voice input)
    - Clean up resources (temp files, connections, audio devices)
    - _Requirements: 7.5_

- [x] 16. Update configuration and documentation






  - [x] 16.1 Update config.yaml with new features


    - Add voice_input section (mode, hotkey, vad_threshold, feedback_sound)
    - Add whisper service configuration
    - Add traffic section (enabled, jam_frequency, durations, rush_hour)
    - Add incidents section (enabled, frequency, types, severity_distribution)
    - Add JNativeHook dependency for hotkey detection
    - _Requirements: 11.4, 11.5, 12.1, 13.1_
  
  - [x] 16.2 Update README with new setup instructions


    - Document Whisper STT installation (faster-whisper-server or whisper.cpp)
    - Document voice input configuration (push-to-talk vs voice activation)
    - Document traffic and incident system configuration
    - Add troubleshooting for microphone access and STT issues
    - _Requirements: 11.1, 12.1, 13.1_

- [-] 17. Build and package application




  - [x] 17.1 Create executable JAR

    - Configure Maven to build fat JAR with all dependencies
    - Include JNativeHook for global hotkey support
    - Set Main-Class in manifest
    - _Requirements: 7.1_
  

  - [ ] 17.2 Create comprehensive README
    - Document SCS SDK plugin installation
    - Document Ollama setup and model download
    - Document Kokoro TTS setup
    - Document Whisper STT setup
    - Provide configuration examples for all features
    - Include troubleshooting section
    - _Requirements: 4.5_
