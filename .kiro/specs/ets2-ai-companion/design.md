# Design Document: ETS2 AI Companion System

## Overview

The ETS2 AI Companion System is a Node.js-based mod that runs alongside Euro Truck Simulator 2. It monitors game telemetry via the SCS SDK, generates contextual AI dialogue using Ollama (llama3.1:3b), converts text to speech using Kokoro TTS, and plays audio responses through the system audio output.

The system operates as an event-driven architecture where telemetry changes trigger dialogue generation, which flows through a pipeline: Event Detection → Dialogue Generation (Ollama) → Speech Synthesis (Kokoro) → Audio Playback.

Using JavaScript/Node.js allows better integration with ETS2's modding ecosystem and provides access to native modules for audio playback and system integration.

## Architecture

### High-Level Architecture

```
┌─────────────────┐          ┌──────────────────┐
│   ETS2 Game     │          │   Microphone     │
└────────┬────────┘          └────────┬─────────┘
         │ Telemetry                  │ Audio Input
         ▼                            ▼
┌─────────────────────────────────────────────────────────────────┐
│              AI Companion System (Java)                         │
│                                                                 │
│  ┌──────────────┐    ┌─────────────────┐   ┌────────────────┐ │
│  │  Telemetry   │───▶│  Event Detector │   │ Voice Input    │ │
│  │   Monitor    │    └────────┬────────┘   │ Manager        │ │
│  │  (JNA/Shared │             │            │ (PTT/VAD)      │ │
│  │   Memory)    │             │            └───────┬────────┘ │
│  └──────────────┘             │                    │          │
│         │                     │                    ▼          │
│         │                     │            ┌────────────────┐ │
│         │                     │            │ Speech         │ │
│         │                     │            │ Recognition    │◀─Whisper
│         │                     │            │ Engine         │  (localhost:8000)
│         │                     │            └───────┬────────┘ │
│         │                     │                    │          │
│         ▼                     ▼                    │          │
│  ┌──────────────┐    ┌────────────────────────────┘          │
│  │  Traffic     │    │                                        │
│  │  Manager     │    │                                        │
│  └──────┬───────┘    │                                        │
│         │            │                                        │
│         ▼            │                                        │
│  ┌──────────────┐    │                                        │
│  │  Incident    │    │                                        │
│  │  Manager     │    │                                        │
│  └──────┬───────┘    │                                        │
│         │            │                                        │
│         └────────────┼────────────────────────────────────┐   │
│                      ▼                                    │   │
│             ┌──────────────────┐                          │   │
│             │  Character       │                          │   │
│             │  Manager         │                          │   │
│             └────────┬─────────┘                          │   │
│                      │                                    │   │
│                      ▼                                    │   │
│             ┌──────────────────┐                          │   │
│             │  Dialogue        │                          │   │
│             │  Generator       │◀───Ollama                │   │
│             │  (HTTP Client)   │    (localhost:11434)     │   │
│             └────────┬─────────┘                          │   │
│                      │                                    │   │
│                      ▼                                    │   │
│             ┌──────────────────┐                          │   │
│             │  TTS Engine      │◀───Kokoro                │   │
│             │  (HTTP Client)   │    (localhost:8880)      │   │
│             └────────┬─────────┘                          │   │
│                      │                                    │   │
│                      ▼                                    │   │
│             ┌──────────────────┐                          │   │
│             │  Audio Player    │                          │   │
│             │  (JavaSound)     │                          │   │
│             └──────────────────┘                          │   │
│                                                           │   │
└───────────────────────────────────────────────────────────┘   │
         │                                                      │
         ▼                                                      │
   System Audio Output                                         │
                                                               │
   (Traffic & Incident Managers feed events to Character Manager)
```

### Component Responsibilities

1. **Telemetry Monitor**: Polls SCS SDK at 10Hz, maintains current game state
2. **Event Detector**: Compares telemetry snapshots to identify events (collision, speeding, job changes, traffic jams, crashes)
3. **Character Manager**: Manages dispatcher, co-driver, navigator, and AI drivers; prevents overlapping dialogue
4. **Dialogue Generator**: Sends prompts to Ollama with context and character personality
5. **TTS Engine**: Converts generated text to speech via Kokoro API
6. **Audio Player**: Queues and plays audio files through system output
7. **Autopilot Controller**: Enables co-driver to control the truck via SCS SDK input injection
8. **Navigation System**: Calculates routes and generates turn-by-turn instructions
9. **AI Driver Manager**: Spawns and manages AI truck drivers on nearby routes
10. **Speech Recognition Engine**: Captures microphone input and converts speech to text
11. **Voice Input Manager**: Handles push-to-talk and voice activity detection
12. **Traffic Manager**: Generates and manages traffic jam events with AI truck spawning
13. **Incident Manager**: Creates and manages crash events and road incidents

## Components and Interfaces

### 1. Telemetry Monitor

**Purpose**: Interface with SCS SDK to retrieve real-time game data

**Key Classes**:
- `TelemetryMonitor`: Main polling loop and state management
- `TelemetryData`: Data class representing current game state

**Interface**:
```javascript
class TelemetryMonitor {
    connect(): Promise<boolean>
    poll(): TelemetryData
    isGameRunning(): boolean
    disconnect(): void
}
```

**Implementation Notes**:
- Use `ets2-telemetry` npm package or similar Node.js binding for SCS SDK
- Poll at 10Hz (100ms intervals) using setInterval
- Cache previous state for event detection
- Handle connection loss gracefully with automatic reconnection

### 2. Event Detector

**Purpose**: Identify meaningful game events from telemetry changes

**Key Classes**:
- `EventDetector`: Compares telemetry snapshots
- `GameEvent`: Enum of event types (COLLISION, SPEEDING, JOB_ACCEPTED, etc.)

**Interface**:
```javascript
class EventDetector {
    detectEvents(prev: TelemetryData, curr: TelemetryData): GameEvent[]
}

class GameEvent {
    type: EventType
    context: Record<string, any>  // Event-specific data
    timestamp: number
}
```

**Event Types**:
- `COLLISION`: Detected via damage increase
- `SPEEDING`: Speed > speed limit
- `JOB_ACCEPTED`: Job status change to active
- `JOB_COMPLETED`: Job status change to completed
- `JOB_LATE`: Delivery time exceeded
- `IDLE_DRIVING`: No events for extended period (triggers casual chat)
- `AUTOPILOT_REQUESTED`: Player requests co-driver to take over
- `AUTOPILOT_ENDED`: Co-driver returns control to player
- `NAVIGATION_TURN`: Upcoming turn or exit
- `AI_DRIVER_NEARBY`: Another AI truck is in proximity
- `AI_DRIVER_PASSING`: AI truck is overtaking or being overtaken
- `TRAFFIC_JAM_ENTERED`: Player speed drops below 20 km/h on highway
- `TRAFFIC_JAM_CLEARED`: Traffic begins moving again
- `CRASH_AHEAD`: Incident detected on route ahead
- `CRASH_SCENE_APPROACHED`: Player approaching visible crash scene
- `PLAYER_SPEECH_INPUT`: Player spoke via microphone

### 3. Character Manager

**Purpose**: Manage AI character state and dialogue scheduling

**Key Classes**:
- `CharacterManager`: Orchestrates character responses
- `Character`: Abstract base class for all AI characters
- `Dispatcher`: Handles job-related events
- `CoDriver`: Handles driving-related events and autopilot
- `Navigator`: Provides turn-by-turn directions
- `AIDriver`: Represents other truck drivers on the road

**Interface**:
```java
public abstract class Character {
    protected String name;
    protected String voiceProfile;
    protected String personality;
    protected boolean enabled;
    protected long lastSpoke;
    
    public abstract boolean shouldRespond(GameEvent event);
    public abstract String getPrompt(GameEvent event, TelemetryData context);
}

public class CharacterManager {
    public void handleEvent(GameEvent event, TelemetryData context);
    public boolean canSpeak(Character character);  // Prevents overlap
}
```

**Design Decisions**:
- Each character has a cooldown period (5-10 seconds) to prevent spam
- Priority system: Navigator > Dispatcher > CoDriver > AIDriver for simultaneous events
- Characters maintain conversation history (last 5 exchanges)
- AI drivers are dynamically spawned based on player location
- Navigator interrupts other characters for critical navigation instructions

### 4. Dialogue Generator

**Purpose**: Generate contextual dialogue using Ollama

**Key Classes**:
- `DialogueGenerator`: Ollama HTTP client wrapper
- `DialogueRequest`: Request parameters
- `DialogueResponse`: Generated text

**Interface**:
```java
public class DialogueGenerator {
    private String model;
    private String baseUrl;
    private HttpClient httpClient;
    
    public DialogueGenerator(String model, String baseUrl);
    public String generate(String prompt, Character character, List<String> history);
    public boolean isAvailable();
}
```

**Prompt Engineering**:
- System prompt defines character personality
- User prompt includes event type and telemetry context
- Keep prompts concise (< 200 tokens) for fast generation
- Request short responses (1-2 sentences)

**Example Prompt Structure**:
```
System: You are a gruff truck dispatcher named Mike. Keep responses brief and realistic.
User: The driver just completed a delivery from Berlin to Prague. 
Delivery time: 4h 23m. Damage: 2%. Late by: 0 minutes.
Generate a short response.
```

### 5. TTS Engine

**Purpose**: Convert text to speech using Kokoro TTS

**Key Classes**:
- `TTSEngine`: Kokoro API HTTP client
- `TTSRequest`: Text and voice profile
- `TTSResponse`: Audio file path

**Interface**:
```java
public class TTSEngine {
    private String baseUrl;
    private HttpClient httpClient;
    
    public TTSEngine(String baseUrl);
    public Path synthesize(String text, String voice);
    public boolean isAvailable();
}
```

**Implementation Notes**:
- Use Java HttpClient to call Kokoro's OpenAI-compatible API
- Send POST request to `/v1/audio/speech` with JSON body
- Save audio stream to temp directory with unique filenames (UUID-based)
- Clean up old audio files periodically using scheduled task
- Handle API errors gracefully (log and skip audio)

**Voice Mapping**:
- Dispatcher: `"af_sky"` (authoritative voice)
- CoDriver: `"af_bella"` (friendly female voice, stays consistent)
- Navigator: `"am_michael"` (professional male GPS voice)
- AI Drivers: Randomly assigned from pool (`"am_adam"`, `"am_liam"`, `"am_eric"`) at spawn, then fixed
- Configurable via config file

### 6. Audio Player

**Purpose**: Play generated audio through system output

**Key Classes**:
- `AudioPlayer`: Manages playback queue
- `AudioQueue`: Thread-safe queue for audio files

**Interface**:
```java
public class AudioPlayer {
    private BlockingQueue<Path> audioQueue;
    private ExecutorService playbackExecutor;
    
    public void play(Path audioFile);
    public boolean isPlaying();
    public void stop();
    public void clearQueue();
}
```

**Implementation Notes**:
- Use Java Sound API (javax.sound.sampled) for audio playback
- BlockingQueue for thread-safe audio queueing
- ExecutorService for non-blocking playback
- Support MP3 format (may need JLayer library)
- Auto-delete audio files after playback
- Handle audio device errors gracefully

### 7. Autopilot Controller

**Purpose**: Enable co-driver to control the truck

**Key Classes**:
- `AutopilotController`: Manages autopilot state and control
- `TruckController`: Sends input commands to ETS2 via SCS SDK
- `PIDController`: PID control for steering and speed

**Interface**:
```java
public class AutopilotController {
    private PIDController steeringPID;
    private PIDController speedPID;
    
    public void enable();
    public void disable();
    public boolean isActive();
    public void update(TelemetryData telemetry, Route route);
}
```

**Implementation Notes**:
- Use SCS SDK input injection to control steering, throttle, brake
- Simple PID controller for steering and speed
- Follow calculated route from Navigation System
- Obey traffic rules (speed limits, traffic lights)
- Disable on player input (any key press)

### 8. Navigation System

**Purpose**: Calculate routes and provide turn-by-turn directions

**Key Classes**:
- `NavigationSystem`: Route calculation and guidance
- `Route`: Waypoint list from origin to destination
- `Waypoint`: Position and instruction type
- `AStarPathfinder`: A* pathfinding implementation

**Interface**:
```java
public class NavigationSystem {
    private AStarPathfinder pathfinder;
    
    public Route calculateRoute(Position origin, Position destination);
    public Optional<String> getNextInstruction(Position position, Route route);
    public boolean isOffRoute(Position position, Route route);
}
```

**Implementation Notes**:
- Use ETS2 map data or OpenStreetMap for road network
- A* pathfinding for route calculation
- Generate instructions at decision points (turns, exits)
- Announce instructions 500m before action required
- Recalculate route if player goes off-route

### 9. AI Driver Manager

**Purpose**: Spawn and manage AI truck drivers

**Key Classes**:
- `AIDriverManager`: Spawns and tracks AI drivers
- `AIDriver`: Individual AI driver character (extends Character)
- `ProximityDetector`: Detects nearby AI drivers

**Interface**:
```java
public class AIDriverManager {
    private List<AIDriver> activeDrivers;
    private ProximityDetector proximityDetector;
    
    public void spawnDrivers(Position playerPosition, int count);
    public List<AIDriver> getNearbyDrivers(Position playerPosition, double radius);
    public void update(TelemetryData telemetry);
}

public class AIDriver extends Character {
    private String truckId;
    private Position position;
    private Route route;
}
```

**Implementation Notes**:
- Spawn 2-3 AI drivers within 5km of player
- Each AI driver has unique name, personality, and voice (assigned from voice pool at spawn)
- Once assigned, an AI driver keeps the same voice for their entire lifetime
- AI drivers follow their own routes (random destinations)
- Detect proximity using position distance calculation
- Generate CB radio chatter when passing or being passed
- Despawn AI drivers when > 10km away
- When respawning in new area, new AI drivers get new voice assignments

### 10. Speech Recognition Engine

**Purpose**: Convert player voice input to text for two-way conversations

**Key Classes**:
- `SpeechRecognitionEngine`: Interface to speech-to-text service
- `AudioCapture`: Captures microphone input
- `STTRequest`: Audio data and configuration
- `STTResponse`: Transcribed text

**Interface**:
```java
public class SpeechRecognitionEngine {
    private String serviceUrl;
    private String model;
    private HttpClient httpClient;
    
    public SpeechRecognitionEngine(String serviceUrl, String model);
    public String transcribe(byte[] audioData);
    public boolean isAvailable();
}

public class AudioCapture {
    private TargetDataLine microphone;
    private boolean isRecording;
    
    public void startCapture();
    public void stopCapture();
    public byte[] getAudioData();
}
```

**Implementation Notes**:
- Use Java Sound API (javax.sound.sampled) for microphone capture
- Support Whisper API (OpenAI-compatible) or local Whisper model
- Capture audio in 16kHz, 16-bit, mono format
- Send audio to STT service as WAV or MP3
- Handle recognition errors gracefully (retry or skip)
- Typical latency: 1-3 seconds for transcription

**Service Options**:
- **Local Whisper**: Run whisper.cpp or faster-whisper locally
- **OpenAI Whisper API**: Cloud-based (requires internet)
- **Google Speech-to-Text**: Alternative cloud option
- Configurable via config file

### 11. Voice Input Manager

**Purpose**: Manage voice input activation and routing

**Key Classes**:
- `VoiceInputManager`: Coordinates voice input flow
- `PushToTalkHandler`: Monitors hotkey for activation
- `VoiceActivityDetector`: Detects speech automatically
- `ConversationRouter`: Routes input to appropriate character

**Interface**:
```java
public class VoiceInputManager {
    private PushToTalkHandler pttHandler;
    private VoiceActivityDetector vadDetector;
    private ConversationRouter router;
    private SpeechRecognitionEngine sttEngine;
    private boolean isListening;
    
    public void enablePushToTalk(String hotkey);
    public void enableVoiceActivation(double threshold);
    public void processVoiceInput(String transcribedText, TelemetryData context);
}

public class ConversationRouter {
    public Character determineTarget(TelemetryData telemetry, List<AIDriver> nearbyDrivers);
}
```

**Implementation Notes**:
- Use JNativeHook for global hotkey detection
- Voice Activity Detection: Monitor audio amplitude/energy
- VAD threshold configurable (default: -30 dB)
- Route to nearest AI driver if within 500m, otherwise co-driver
- Provide visual/audio feedback when listening (optional beep)
- Queue voice inputs if character is already speaking

**Activation Modes**:
- **Push-to-Talk**: Hold configured key (default: Right Ctrl)
- **Voice Activation**: Automatic detection when speaking
- **Hybrid**: PTT overrides VAD for explicit control

### 12. Traffic Manager

**Purpose**: Generate and manage realistic traffic jam events

**Key Classes**:
- `TrafficManager`: Orchestrates traffic jam events
- `TrafficJam`: Represents an active congestion event
- `CongestionDetector`: Identifies when player enters traffic
- `TrafficSpawner`: Spawns AI trucks for traffic density

**Interface**:
```java
public class TrafficManager {
    private List<TrafficJam> activeJams;
    private CongestionDetector detector;
    private TrafficSpawner spawner;
    
    public void update(TelemetryData telemetry);
    public void createTrafficJam(Position location, TrafficJamType type, int severity);
    public void clearTrafficJam(TrafficJam jam);
}

public class TrafficJam {
    private Position location;
    private TrafficJamType type;  // ACCIDENT, CONSTRUCTION, RUSH_HOUR
    private int severity;  // 1-5 (number of lanes affected)
    private long startTime;
    private long duration;
    private List<AIDriver> involvedDrivers;
}

public class CongestionDetector {
    public boolean isInCongestion(TelemetryData telemetry);
    public int estimateSeverity(float speed, float speedLimit);
}
```

**Implementation Notes**:
- Detect congestion: speed < 20 km/h on highways for > 30 seconds
- Spawn 5-15 AI trucks ahead based on severity
- Position trucks in realistic traffic pattern (lanes, spacing)
- Generate CB radio chatter from multiple drivers
- Gradually clear traffic after cause is resolved
- Duration: 2-10 minutes depending on type

**Traffic Jam Types**:
- **ACCIDENT**: Caused by crash event, blocks 1-2 lanes
- **CONSTRUCTION**: Scheduled roadwork, reduces lanes
- **RUSH_HOUR**: Time-based congestion (morning/evening)
- **RANDOM**: Spontaneous slowdown, clears quickly

**Spawning Strategy**:
- Place trucks 50-200m ahead of player
- Stagger positions across lanes
- Some trucks stationary, others crawling (5-15 km/h)
- Maintain safe following distances
- Despawn trucks as player passes and traffic clears

### 13. Incident Manager

**Purpose**: Create and manage crash events and road incidents

**Key Classes**:
- `IncidentManager`: Orchestrates crash and breakdown events
- `Incident`: Represents a road incident
- `IncidentSpawner`: Places incident vehicles
- `IncidentNotifier`: Announces incidents via CB radio

**Interface**:
```java
public class IncidentManager {
    private List<Incident> activeIncidents;
    private Random random;
    private IncidentSpawner spawner;
    private IncidentNotifier notifier;
    
    public void update(TelemetryData telemetry);
    public void createIncident(Position location, IncidentType type);
    public void clearIncident(Incident incident);
    public List<Incident> getIncidentsAhead(Position playerPos, double distance);
}

public class Incident {
    private Position location;
    private IncidentType type;  // COLLISION, JACKKNIFE, BREAKDOWN
    private int severity;  // 1-3 (lanes blocked)
    private long timestamp;
    private boolean causesTrafficJam;
    private List<String> involvedVehicles;  // Vehicle models
}

public enum IncidentType {
    COLLISION,      // Two vehicles crashed
    JACKKNIFE,      // Truck jackknifed across lanes
    BREAKDOWN,      // Vehicle stopped on shoulder
    ROLLOVER        // Vehicle overturned
}
```

**Implementation Notes**:
- Random incident generation: configurable frequency (default: 1 per 30 minutes)
- Generate incidents 2-10 km ahead on player's route
- Announce via CB radio when 5 km away
- Spawn damaged/stopped vehicles at incident location
- Severe incidents (severity 2-3) trigger traffic jams
- Clear incident 2 km after player passes
- Co-driver comments when approaching visible scene

**Incident Generation**:
- Check every 5 minutes if incident should spawn
- Probability based on: time of day, weather, road type
- Higher probability on highways and at night
- Place at realistic locations (curves, intersections)

**Visual Representation**:
- Spawn 1-3 AI trucks/vehicles at incident location
- Position vehicles in crashed/damaged state (if SDK allows)
- Add emergency vehicles for severe incidents (optional)
- Flashing lights or hazard markers (if possible)

**CB Radio Announcements**:
- "Heads up, there's a jackknifed truck at mile marker 42"
- "Accident ahead, right lane blocked"
- "Looks like a breakdown on the shoulder near exit 15"
- Multiple AI drivers comment as they pass

**Navigation Integration**:
- Navigator announces incidents ahead
- Suggests lane changes or route alternatives
- Updates ETA based on expected delays

### 14. Configuration Manager

**Purpose**: Load and manage user configuration

**Key Classes**:
- `Config`: Configuration data class
- `ConfigLoader`: YAML parser

**Interface**:
```java
public class Config {
    private boolean dispatcherEnabled;
    private boolean codriverEnabled;
    private boolean navigatorEnabled;
    private boolean aiDriversEnabled;
    private String dispatcherVoice;
    private String codriverVoice;
    private String navigatorVoice;
    private String ollamaUrl;
    private String ollamaModel;
    private String kokoroUrl;
    private int telemetryPollRate;
    private boolean autopilotEnabled;
    private int maxAiDrivers;
    
    public static Config load(Path path);
}
```

**Configuration File** (`config.yaml`):
```yaml
characters:
  dispatcher:
    enabled: true
    voice: "af_sky"
    personality: "gruff, professional, occasionally sarcastic"
  codriver:
    enabled: true
    voice: "af_bella"  # Fixed voice for your co-driver
    personality: "friendly, chatty, safety-conscious"
  navigator:
    enabled: true
    voice: "am_michael"  # Professional male GPS voice
    personality: "calm, clear, professional GPS voice"
  ai_drivers:
    enabled: true
    max_count: 3
    voice_pool: ["am_adam", "am_liam", "am_eric"]  # Each AI driver gets assigned one voice permanently

features:
  autopilot: true
  navigation: true
  cb_radio: true
  voice_input: true
  traffic_jams: true
  incidents: true

voice_input:
  mode: "push_to_talk"  # Options: "push_to_talk", "voice_activation", "hybrid"
  hotkey: "Right Ctrl"
  vad_threshold: -30  # dB, for voice activation mode
  feedback_sound: true  # Play beep when listening starts

services:
  ollama:
    url: "http://localhost:11434"
    model: "llama3.1:3b"
  kokoro:
    url: "http://localhost:8880/v1"
  whisper:
    url: "http://localhost:8000/v1"  # Local Whisper API
    model: "base"  # Options: tiny, base, small, medium, large

telemetry:
  poll_rate_hz: 10

traffic:
  enabled: true
  jam_frequency: 0.3  # Probability per hour
  min_duration_minutes: 2
  max_duration_minutes: 10
  rush_hour_enabled: true
  rush_hour_times: ["07:00-09:00", "17:00-19:00"]

incidents:
  enabled: true
  frequency_per_hour: 2.0
  types:
    collision: 0.4
    jackknife: 0.3
    breakdown: 0.2
    rollover: 0.1
  severity_distribution:
    minor: 0.5  # Shoulder only
    moderate: 0.3  # 1 lane blocked
    severe: 0.2  # 2+ lanes blocked
  
audio:
  volume: 0.8
  microphone_device: "default"  # Or specific device name
```

## Data Models

### TelemetryData

```java
public class TelemetryData {
    private long timestamp;
    private float speed;  // km/h
    private float speedLimit;  // km/h
    private float damage;  // percentage
    private float fuel;  // percentage
    private boolean jobActive;
    private String jobDestination;
    private long jobDeadline;  // unix timestamp
    private int jobIncome;
    private Position position;  // x, y, z
    private Rotation rotation;  // pitch, yaw, roll
    private boolean isPaused;
    private float steering;  // -1 to 1
    private float throttle;  // 0 to 1
    private float brake;  // 0 to 1
}
```

### GameEvent

```java
public class GameEvent {
    private EventType type;
    private long timestamp;
    private Map<String, Object> context;
}

public enum EventType {
    COLLISION,
    SPEEDING,
    JOB_ACCEPTED,
    JOB_COMPLETED,
    JOB_LATE,
    IDLE_DRIVING,
    AUTOPILOT_REQUESTED,
    AUTOPILOT_ENDED,
    NAVIGATION_TURN,
    AI_DRIVER_NEARBY,
    AI_DRIVER_PASSING
}
```

### DialogueContext

```java
public class DialogueContext {
    private GameEvent event;
    private TelemetryData telemetry;
    private Character character;
    private List<String> history;  // Last 5 exchanges
}

public class Route {
    private List<Waypoint> waypoints;
    private double totalDistance;
    private double estimatedTime;
}

public class Waypoint {
    private Position position;
    private String instruction;  // "Turn left", "Take exit 42", etc.
    private double distanceFromPrev;
}

public class Position {
    private double x;
    private double y;
    private double z;
}

public class Rotation {
    private float pitch;
    private float yaw;
    private float roll;
}

public class VoiceInput {
    private String transcribedText;
    private long timestamp;
    private Character targetCharacter;
    private float confidence;  // STT confidence score
}

public class TrafficJam {
    private String id;
    private Position location;
    private TrafficJamType type;
    private int severity;  // 1-5
    private long startTime;
    private long estimatedDuration;
    private List<AIDriver> spawnedDrivers;
    private boolean isActive;
}

public enum TrafficJamType {
    ACCIDENT,
    CONSTRUCTION,
    RUSH_HOUR,
    RANDOM
}

public class Incident {
    private String id;
    private Position location;
    private IncidentType type;
    private int severity;  // 1-3 (lanes blocked)
    private long timestamp;
    private boolean causesTrafficJam;
    private List<String> involvedVehicles;
    private boolean announced;  // Has been announced via CB
    private boolean playerPassed;  // Player has passed the scene
}

public enum IncidentType {
    COLLISION,
    JACKKNIFE,
    BREAKDOWN,
    ROLLOVER
}
```

## Error Handling

### Connection Failures

**Ollama Unavailable**:
- Log error on startup
- Retry connection every 30 seconds
- Disable dialogue generation until connected
- Show warning in console

**Kokoro Unavailable**:
- Log error when TTS fails
- Continue operation without audio
- Retry on next dialogue generation
- Optionally display text in console

**SCS SDK Unavailable**:
- Wait for ETS2 to start
- Poll for connection every 5 seconds
- Exit gracefully if game closes

### Runtime Errors

**Dialogue Generation Timeout**:
- Set 5-second timeout for Ollama requests
- Fall back to pre-defined responses if timeout occurs
- Log timeout events

**Audio Playback Failure**:
- Log error and continue
- Clean up failed audio files
- Don't block on playback errors

**Memory Management**:
- Limit conversation history to 5 exchanges per character
- Clean up temp audio files older than 1 hour
- Monitor process memory usage

## Testing Strategy

### Unit Tests

**Components to Test**:
- `EventDetector`: Verify event detection logic with mock telemetry
- `Character.should_respond()`: Test event filtering per character
- `Config.load()`: Test configuration parsing
- `AudioPlayer`: Test queue management

**Mocking**:
- Mock Ollama API responses
- Mock Kokoro API responses
- Mock telemetry data

### Integration Tests

**End-to-End Flows**:
1. Telemetry → Event Detection → Dialogue Generation → TTS → Audio
2. Configuration loading and character initialization
3. Error handling for unavailable services

**Test Scenarios**:
- Collision event triggers co-driver response
- Job completion triggers dispatcher response
- Overlapping events respect priority and cooldowns
- Service unavailability doesn't crash system

### Manual Testing

**With ETS2**:
- Run system alongside actual game
- Verify audio timing and relevance
- Test all event types in-game
- Verify performance impact is minimal

**Performance Metrics**:
- CPU usage < 10% during idle
- Memory usage < 200MB
- Dialogue generation < 2 seconds
- TTS generation < 1 second
- No input lag to game

## Performance Considerations

### Resource Optimization

**Ollama**:
- Use llama3.1:3b (smallest viable model)
- Set max_tokens to 50 for responses
- Consider caching common responses

**Telemetry Polling**:
- 10Hz is sufficient for event detection
- Use delta comparison to minimize processing
- Skip processing when game is paused

**Audio**:
- Use compressed audio format (MP3)
- Delete audio files immediately after playback
- Limit queue size to 3 items

### Concurrency

**Threading Model**:
- Main thread: Telemetry polling and event detection
- Worker thread: Dialogue generation (blocking Ollama calls)
- Worker thread: TTS generation (blocking Kokoro calls)
- Worker thread: Audio playback

**Async Operations**:
- Use asyncio for telemetry polling
- Use thread pool for LLM and TTS calls
- Use queue for audio playback

## Deployment

### Prerequisites

**Software Requirements**:
- Java 17+ (JDK)
- Maven or Gradle for build management
- Ollama with llama3.1:3b model installed
- Kokoro TTS server running on localhost:8880
- ETS2 with SCS SDK telemetry plugin installed

**Java Dependencies** (Maven):
- `net.java.dev.jna:jna` (for shared memory access)
- `com.fasterxml.jackson.core:jackson-databind` (JSON parsing)
- `org.yaml:snakeyaml` (YAML configuration)
- `org.apache.httpcomponents.client5:httpclient5` (HTTP client)
- `javazoom:jlayer` (MP3 playback support)
- `org.slf4j:slf4j-api` (logging)
- `com.github.kwhat:jnativehook` (global hotkey detection for push-to-talk)

### Installation Steps

1. **Install SCS SDK Telemetry Plugin**:
   - Download the SCS SDK telemetry plugin DLL
   - Copy to `Documents\Euro Truck Simulator 2\bin\win_x64\plugins\`
   - The plugin creates shared memory region when ETS2 runs

2. **Install Ollama**:
   - Download and install Ollama
   - Start Ollama: `ollama serve`
   - Pull model: `ollama pull llama3.1:3b`

3. **Start Kokoro TTS Server**:
   - Run Kokoro TTS on localhost:8880

4. **Install and Start Whisper STT** (for voice input):
   - Option A: Use faster-whisper server
     ```bash
     pip install faster-whisper-server
     faster-whisper-server --model base --port 8000
     ```
   - Option B: Use whisper.cpp with HTTP server
   - Option C: Use OpenAI Whisper API (cloud-based)
   - Configure in config.yaml under `services.whisper`

5. **Build the Application**:
   - Clone repository
   - Run: `mvn clean package` or `gradle build`
   - This creates an executable JAR

5. **Configure**:
   - Edit `config.yaml` to customize voices and settings

6. **Run**:
   - `java -jar ets2-ai-companion.jar`
   - Start ETS2
   - The app will detect the game and begin monitoring

### Directory Structure

```
ets2-ai-companion/
├── pom.xml                 # Maven build configuration
├── config.yaml             # User configuration
├── README.md               # Setup instructions
├── src/
│   └── main/
│       ├── java/
│       │   └── com/
│       │       └── ets2companion/
│       │           ├── Main.java
│       │           ├── telemetry/
│       │           │   ├── TelemetryMonitor.java
│       │           │   ├── SharedMemoryReader.java
│       │           │   └── models/
│       │           │       ├── TelemetryData.java
│       │           │       ├── Position.java
│       │           │       └── Rotation.java
│       │           ├── events/
│       │           │   ├── EventDetector.java
│       │           │   ├── GameEvent.java
│       │           │   └── EventType.java
│       │           ├── characters/
│       │           │   ├── CharacterManager.java
│       │           │   ├── Character.java
│       │           │   ├── Dispatcher.java
│       │           │   ├── CoDriver.java
│       │           │   ├── Navigator.java
│       │           │   └── AIDriver.java
│       │           ├── dialogue/
│       │           │   ├── DialogueGenerator.java
│       │           │   └── DialogueContext.java
│       │           ├── tts/
│       │           │   ├── TTSEngine.java
│       │           │   └── TTSRequest.java
│       │           ├── audio/
│       │           │   ├── AudioPlayer.java
│       │           │   └── AudioQueue.java
│       │           ├── autopilot/
│       │           │   ├── AutopilotController.java
│       │           │   ├── TruckController.java
│       │           │   └── PIDController.java
│       │           ├── navigation/
│       │           │   ├── NavigationSystem.java
│       │           │   ├── AStarPathfinder.java
│       │           │   ├── Route.java
│       │           │   └── Waypoint.java
│       │           ├── aidrivers/
│       │           │   ├── AIDriverManager.java
│       │           │   └── ProximityDetector.java
│       │           ├── voice/
│       │           │   ├── VoiceInputManager.java
│       │           │   ├── SpeechRecognitionEngine.java
│       │           │   ├── AudioCapture.java
│       │           │   ├── PushToTalkHandler.java
│       │           │   ├── VoiceActivityDetector.java
│       │           │   └── ConversationRouter.java
│       │           ├── traffic/
│       │           │   ├── TrafficManager.java
│       │           │   ├── TrafficJam.java
│       │           │   ├── CongestionDetector.java
│       │           │   └── TrafficSpawner.java
│       │           ├── incidents/
│       │           │   ├── IncidentManager.java
│       │           │   ├── Incident.java
│       │           │   ├── IncidentSpawner.java
│       │           │   └── IncidentNotifier.java
│       │           └── config/
│       │               ├── Config.java
│       │               └── ConfigLoader.java
│       └── resources/
│           ├── config.yaml
│           └── logback.xml
├── data/
│   └── map/                # Map data for navigation
├── temp/                   # Temporary audio files
├── logs/                   # Application logs
└── target/                 # Build output (JAR file)
```

## Autopilot Implementation Details

### Control Strategy

The autopilot uses a simple but effective control system:

**Steering Control**:
- Calculate angle to next waypoint
- PID controller to smooth steering inputs
- Reduce steering sensitivity at high speeds
- Emergency steering for obstacle avoidance (if collision detected)

**Speed Control**:
- Target speed = min(speed_limit, 90 km/h)
- Reduce speed before turns (based on turn angle)
- Gradual acceleration/deceleration for smooth driving
- Full brake on emergency (obstacle ahead)

**Lane Keeping**:
- Use road position data from telemetry
- Keep truck centered in lane
- Signal before lane changes (if overtaking)

**Limitations**:
- Basic pathfinding (may not handle complex intersections perfectly)
- No advanced traffic awareness (relies on game AI traffic)
- Player can override at any time by pressing any control key

## Navigation Implementation Details

### Route Calculation

**Data Source Options**:
1. **ETS2 Map Data**: Extract from game files (most accurate)
2. **OpenStreetMap**: Use real-world road data (easier to implement)
3. **Hybrid**: OSM for major routes, interpolate for game-specific roads

**Pathfinding**:
- A* algorithm with distance heuristic
- Weight roads by type (highways preferred over local roads)
- Consider truck restrictions (height, weight limits)

**Instruction Generation**:
- Detect decision points (intersections, exits, merges)
- Generate natural language instructions
- Announce 500m before action, repeat at 100m if needed

### Voice Instructions

**Example Instructions**:
- "In 500 meters, take the exit toward Prague"
- "Turn left onto Highway 5"
- "Continue straight for 15 kilometers"
- "You have arrived at your destination"
- "Recalculating route..."

## AI Driver Implementation Details

### Spawning Strategy

**When to Spawn**:
- On game start
- When player enters new region
- When AI driver count drops below minimum

**Where to Spawn**:
- On same highway as player (ahead or behind)
- On parallel routes (visible from highway)
- At truck stops and rest areas

**Personality Generation**:
- Random selection from personality templates
- Each driver has: name, age, experience level, mood
- Personality affects dialogue style and topics

### Interaction Triggers

**Proximity-Based**:
- Within 500m: Enable interaction
- Passing/being passed: Generate comment
- At rest stop together: Casual conversation

**CB Radio Simulation**:
- Random chatter every 5-10 minutes
- Traffic warnings ("Smokey at mile marker 42")
- Weather comments
- Casual trucking talk

**Conversation Topics**:
- Road conditions
- Traffic
- Weather
- Trucking stories
- Destination cities
- Truck models and preferences

## Voice Input Implementation Details

### Speech Recognition Flow

**Activation → Capture → Transcription → Response**:

1. **Activation**:
   - Push-to-Talk: User holds configured hotkey
   - Voice Activation: VAD detects speech energy above threshold
   - Visual feedback: Optional beep or on-screen indicator

2. **Audio Capture**:
   - Start recording from microphone (16kHz, 16-bit, mono)
   - Buffer audio data in memory
   - Stop when: PTT released, silence detected (VAD), or max duration (30s)

3. **Transcription**:
   - Send audio buffer to Whisper API
   - Wait for transcription (typically 1-3 seconds)
   - Handle errors: timeout, service unavailable, low confidence

4. **Conversation Routing**:
   - Determine target character based on context:
     - AI driver within 500m → Route to that driver
     - No nearby drivers → Route to co-driver
     - Navigator active → Route to navigator
   - Add transcribed text to conversation history

5. **Response Generation**:
   - Generate response using Ollama with conversation context
   - Convert to speech via Kokoro
   - Play audio response

### Voice Activity Detection

**Algorithm**:
- Calculate audio energy (RMS) in 100ms windows
- Compare to threshold (configurable, default -30 dB)
- Speech detected: energy > threshold for 3 consecutive windows
- Speech ended: energy < threshold for 10 consecutive windows (1 second)
- Prevents false triggers from background noise

**Calibration**:
- Auto-calibrate threshold based on ambient noise
- User can manually adjust in config
- Higher threshold = less sensitive (fewer false positives)

### Conversation Context

**Maintaining Context**:
- Store last 5 exchanges per character
- Include player input and character response
- Pass context to Ollama for coherent dialogue
- Clear context after 5 minutes of inactivity

**Example Context**:
```
Player: "How much further to the destination?"
Co-Driver: "About 45 kilometers, should be there in 30 minutes."
Player: "Any traffic ahead?"
Co-Driver: "Looks clear for now, smooth sailing."
```

## Traffic Jam Implementation Details

### Congestion Detection

**Detection Logic**:
```java
public boolean isInCongestion(TelemetryData telemetry) {
    // Must be on highway (speed limit > 80 km/h)
    if (telemetry.getSpeedLimit() < 80) return false;
    
    // Speed below 20 km/h for at least 30 seconds
    if (telemetry.getSpeed() < 20) {
        congestionTimer += pollInterval;
        return congestionTimer > 30000;  // 30 seconds
    } else {
        congestionTimer = 0;
        return false;
    }
}
```

### Traffic Spawning

**Spawn Pattern**:
- Determine severity (1-5) based on jam type
- Calculate truck count: severity * 3 (3-15 trucks)
- Position trucks ahead of player:
  - Distance: 50-200m ahead
  - Lanes: Distribute across available lanes
  - Spacing: 10-30m between trucks
  - Speed: 0-15 km/h (some stopped, some crawling)

**Realistic Behavior**:
- Trucks occasionally change lanes
- Some trucks have hazard lights on
- Gradual acceleration as jam clears
- Despawn trucks as player passes

### CB Radio Chatter

**Traffic Jam Dialogue**:
- Initial announcement: "Looks like we got a backup here"
- Frustration: "Been sitting here for 10 minutes already"
- Information: "Accident up ahead, two lanes blocked"
- Clearing: "Finally moving again, about time"

**Multiple Voices**:
- Generate dialogue from 3-5 different AI drivers
- Stagger timing (not all at once)
- Vary personalities (patient, frustrated, informative)

## Incident Implementation Details

### Incident Generation

**Random Generation**:
```java
public void checkForIncident() {
    double probability = config.getIncidentFrequency() / 60.0;  // Per minute
    
    if (random.nextDouble() < probability) {
        // Generate incident 2-10 km ahead
        Position location = calculateAheadPosition(2000 + random.nextInt(8000));
        IncidentType type = selectRandomType();
        int severity = selectRandomSeverity();
        
        createIncident(location, type, severity);
    }
}
```

**Incident Types Distribution**:
- Collision (40%): Two vehicles crashed
- Jackknife (30%): Truck blocking multiple lanes
- Breakdown (20%): Vehicle on shoulder
- Rollover (10%): Overturned vehicle

### Incident Spawning

**Vehicle Placement**:
- Collision: 2 vehicles at angles, damage visible
- Jackknife: 1 truck across 2-3 lanes
- Breakdown: 1 vehicle on shoulder, hazards on
- Rollover: 1 vehicle on side, debris scattered

**Severity Impact**:
- Minor (1): Shoulder only, no lane blockage
- Moderate (2): 1 lane blocked, traffic slows
- Severe (3): 2+ lanes blocked, creates traffic jam

### CB Radio Announcements

**Announcement Timing**:
- First announcement: 5 km before incident
- Reminder: 2 km before incident
- Passing: Comments as player drives by

**Example Announcements**:
- "Heads up, there's a jackknifed truck at mile marker 42"
- "Accident ahead, right lane blocked, take it slow"
- "Looks like a breakdown on the shoulder near exit 15"
- "Rollover on the highway, emergency crews on scene"

### Navigation Integration

**Route Impact**:
- Navigator announces incidents ahead
- Suggests lane changes: "Move to left lane, incident on right"
- Updates ETA based on expected delay
- Offers reroute for severe blockages (if alternate route exists)

### Cleanup

**Incident Lifecycle**:
1. Created: Incident spawned ahead
2. Announced: CB radio notification
3. Approached: Player within 1 km, co-driver comments
4. Passed: Player drives by scene
5. Cleared: 2 km after player passes, despawn vehicles

**Memory Management**:
- Limit active incidents to 3 maximum
- Clear old incidents after 30 minutes
- Despawn vehicles when out of range

## Performance Considerations for New Features

### Voice Input

**Latency**:
- Audio capture: Real-time (no delay)
- Transcription: 1-3 seconds (depends on Whisper model)
- Response generation: 1-2 seconds (Ollama)
- TTS: 0.5-1 second (Kokoro)
- Total: 3-7 seconds from speech to response

**Optimization**:
- Use Whisper "base" model for speed (vs. "large" for accuracy)
- Consider faster-whisper for 2-3x speedup
- Cache common phrases/responses
- Queue voice inputs if character is speaking

### Traffic and Incidents

**Resource Usage**:
- Each AI truck: ~1-2 MB memory
- Max 15 trucks in traffic jam: ~30 MB
- Incident vehicles: ~5 MB per incident
- Total overhead: < 50 MB for all traffic features

**Performance**:
- Spawn trucks gradually (1 per frame) to avoid stuttering
- Use simple AI for traffic trucks (no complex pathfinding)
- Despawn aggressively when out of range
- Limit active incidents to 3 maximum

## Future Enhancements

**Potential Features**:
- Multiple co-driver personalities to choose from
- Weather-based commentary and incidents
- Radio station simulation with AI DJ
- Multiplayer convoy support (AI comments on other players)
- Custom character creation via config
- Web UI for configuration and monitoring
- Advanced autopilot with traffic awareness
- Fuel optimization routing
- Dynamic difficulty (autopilot skill level)
- Voice command system ("Navigate to nearest gas station")
- Emotion detection in player voice (adjust AI responses)
- Multi-language support for voice input/output
- Integration with real-world traffic data
- Seasonal events (holiday traffic, weather patterns)
