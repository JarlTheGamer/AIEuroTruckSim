# Requirements Document

## Introduction

This document defines the requirements for an AI Companion System for Euro Truck Simulator 2 (ETS2). The system will provide dynamic AI dispatchers and co-drivers that interact with the player through voice using the Kokoro TTS engine. The system will monitor game state via the SCS SDK and generate contextual voice responses based on driving events, job status, and player actions.

## Glossary

- **ETS2**: Euro Truck Simulator 2, the target game application
- **AI Companion System**: The software system that provides AI-driven dispatcher and co-driver functionality
- **SCS SDK**: The official Software Development Kit provided by SCS Software for accessing ETS2 telemetry data
- **Kokoro TTS**: A text-to-speech engine accessible via OpenAI-compatible API at localhost:8880
- **Ollama**: A local LLM runtime that hosts small language models for dialogue generation
- **Ollama Model**: The specific language model used for generating dialogue (e.g., "llama3.1:3b")
- **Dispatcher**: An AI character that assigns jobs, provides updates, and comments on job performance
- **Co-Driver**: An AI character that rides along and provides navigation assistance and commentary
- **Game Event**: A detectable change in game state (e.g., collision, speeding, job completion)
- **Voice Profile**: A specific voice configuration in Kokoro (e.g., "af_sky", "af_bella")
- **Telemetry Data**: Real-time game state information provided by the SCS SDK
- **STT**: Speech-to-text, the process of converting spoken audio to written text
- **Speech Recognition Service**: A service that converts audio input to text (e.g., Whisper, Google Speech-to-Text)
- **Push-to-Talk**: An activation method where the user holds a key to enable microphone input
- **Voice Activity Detection**: Automatic detection of when a user is speaking without requiring a button press
- **Traffic Jam**: A congestion event where multiple vehicles are stopped or moving slowly
- **Crash Event**: A simulated road incident involving vehicle collisions or breakdowns
- **CB Radio**: Citizens Band radio, a communication method used by truck drivers
- **Incident Scene**: A location where a crash or breakdown has occurred

## Requirements

### Requirement 1

**User Story:** As a truck driver, I want to hear my dispatcher give me job assignments and feedback, so that the game feels more immersive and realistic.

#### Acceptance Criteria

1. WHEN the player accepts a new job, THE AI Companion System SHALL generate dispatcher dialogue announcing the job details
2. WHEN the player completes a job, THE AI Companion System SHALL generate dispatcher dialogue commenting on the delivery performance
3. WHEN the player is late for a delivery, THE AI Companion System SHALL generate dispatcher dialogue expressing concern about the delay
4. THE AI Companion System SHALL use Kokoro TTS to convert dispatcher text to speech audio
5. THE AI Companion System SHALL play dispatcher audio through the system audio output

### Requirement 2

**User Story:** As a truck driver, I want a co-driver who comments on my driving and can take over when I need a break, so that I have company and assistance during long hauls.

#### Acceptance Criteria

1. WHEN the player collides with an object, THE AI Companion System SHALL generate co-driver dialogue reacting to the collision
2. WHEN the player exceeds the speed limit, THE AI Companion System SHALL generate co-driver dialogue warning about speeding
3. WHEN the player drives for an extended period without incidents, THE AI Companion System SHALL generate co-driver dialogue with casual conversation
4. THE AI Companion System SHALL assign a distinct voice profile to the co-driver character
5. THE AI Companion System SHALL randomize co-driver commentary timing to feel natural
6. WHEN the player requests autopilot, THE AI Companion System SHALL enable the co-driver to take control of the truck
7. WHILE the co-driver is controlling the truck, THE AI Companion System SHALL navigate to the job destination
8. WHEN the co-driver is driving, THE AI Companion System SHALL generate occasional commentary about the route and driving conditions

### Requirement 3

**User Story:** As a truck driver, I want the AI to monitor my game state in real-time, so that voice responses are contextually relevant.

#### Acceptance Criteria

1. THE AI Companion System SHALL connect to the SCS SDK telemetry interface
2. THE AI Companion System SHALL poll telemetry data at a minimum frequency of 10 Hz
3. WHEN telemetry data indicates a collision event, THE AI Companion System SHALL detect the collision within 500 milliseconds
4. WHEN telemetry data indicates speed exceeds the limit, THE AI Companion System SHALL detect the violation within 500 milliseconds
5. THE AI Companion System SHALL track job status changes including acceptance, progress, and completion

### Requirement 4

**User Story:** As a truck driver, I want to configure which AI characters are active, so that I can customize my experience.

#### Acceptance Criteria

1. THE AI Companion System SHALL provide a configuration file for enabling or disabling the dispatcher
2. THE AI Companion System SHALL provide a configuration file for enabling or disabling the co-driver
3. THE AI Companion System SHALL allow selection of voice profiles for each character type
4. WHEN a character is disabled in configuration, THE AI Companion System SHALL not generate dialogue for that character
5. THE AI Companion System SHALL load configuration settings at startup

### Requirement 5

**User Story:** As a truck driver, I want the system to connect to the Kokoro TTS server, so that AI dialogue is converted to natural-sounding speech.

#### Acceptance Criteria

1. THE AI Companion System SHALL connect to the Kokoro TTS API at http://localhost:8880/v1
2. WHEN generating speech, THE AI Companion System SHALL send text and voice profile to the Kokoro API
3. WHEN the Kokoro API returns audio data, THE AI Companion System SHALL save the audio to a temporary file
4. THE AI Companion System SHALL play the generated audio file through the system audio output
5. IF the Kokoro API is unavailable, THEN THE AI Companion System SHALL log an error and continue operation without audio

### Requirement 6

**User Story:** As a truck driver, I want AI dialogue to be generated dynamically based on context, so that responses feel unique and not repetitive.

#### Acceptance Criteria

1. THE AI Companion System SHALL use Ollama with the llama3.1:3b model to generate contextual dialogue based on game events
2. WHEN generating dialogue, THE AI Companion System SHALL include relevant telemetry data as context
3. THE AI Companion System SHALL maintain conversation history to ensure coherent multi-turn interactions
4. THE AI Companion System SHALL generate dialogue that matches the personality of each character type
5. THE AI Companion System SHALL limit dialogue generation to prevent overlapping speech

### Requirement 7

**User Story:** As a truck driver, I want the system to run alongside ETS2 without impacting game performance, so that my gameplay experience is smooth.

#### Acceptance Criteria

1. THE AI Companion System SHALL run as a separate process from ETS2
2. THE AI Companion System SHALL use a lightweight LLM (llama3.1:3b) to minimize resource consumption
3. THE AI Companion System SHALL process telemetry data without introducing input lag to the game
4. THE AI Companion System SHALL queue audio playback to prevent system audio conflicts
5. WHEN ETS2 exits, THE AI Companion System SHALL detect the exit and shut down gracefully

### Requirement 8

**User Story:** As a truck driver, I want the system to connect to my local Ollama instance, so that dialogue generation works offline and doesn't require cloud services.

#### Acceptance Criteria

1. THE AI Companion System SHALL connect to Ollama running on localhost
2. THE AI Companion System SHALL use the llama3.1:3b model for dialogue generation
3. IF Ollama is unavailable at startup, THEN THE AI Companion System SHALL log an error and retry connection
4. THE AI Companion System SHALL send prompts to Ollama with character personality and game context
5. WHEN Ollama returns generated text, THE AI Companion System SHALL pass the text to Kokoro TTS for speech synthesis


### Requirement 9

**User Story:** As a truck driver, I want AI drivers in other trucks that I can talk to, so that I feel like I'm part of a trucking community.

#### Acceptance Criteria

1. THE AI Companion System SHALL spawn AI truck drivers on the same routes as the player
2. WHEN the player is near an AI truck driver, THE AI Companion System SHALL enable voice communication with that driver
3. THE AI Companion System SHALL generate unique personalities for each AI truck driver
4. WHEN the player initiates conversation with an AI driver, THE AI Companion System SHALL generate contextual responses
5. THE AI Companion System SHALL assign distinct voice profiles to different AI truck drivers
6. WHEN AI drivers pass the player or are passed by the player, THE AI Companion System SHALL generate occasional CB radio chatter

### Requirement 10

**User Story:** As a truck driver, I want a navigation AI that tells me where to go, so that I don't have to constantly check the map.

#### Acceptance Criteria

1. THE AI Companion System SHALL provide a navigation AI character with a distinct voice
2. WHEN the player has an active job, THE AI Companion System SHALL generate turn-by-turn navigation instructions
3. WHEN the player misses a turn, THE AI Companion System SHALL generate rerouting instructions
4. WHEN the player is approaching the destination, THE AI Companion System SHALL announce arrival information
5. THE AI Companion System SHALL announce upcoming highway exits, rest stops, and fuel stations

### Requirement 11

**User Story:** As a truck driver, I want to speak to my co-driver and other AI drivers using my microphone, so that I can have natural two-way conversations while driving.

#### Acceptance Criteria

1. THE AI Companion System SHALL capture audio input from the system microphone
2. WHEN the player activates voice input, THE AI Companion System SHALL convert speech to text using a speech recognition service
3. WHEN speech-to-text conversion completes, THE AI Companion System SHALL send the transcribed text to the active AI character for response generation
4. THE AI Companion System SHALL support push-to-talk activation via configurable hotkey
5. THE AI Companion System SHALL support voice activity detection to automatically detect when the player is speaking
6. WHEN the player speaks while near an AI driver, THE AI Companion System SHALL direct the conversation to that specific AI driver
7. WHEN the player speaks without a nearby AI driver, THE AI Companion System SHALL direct the conversation to the co-driver by default
8. THE AI Companion System SHALL provide visual feedback indicating when voice input is active and being processed

### Requirement 12

**User Story:** As a truck driver, I want to encounter traffic jams where many trucks are stopped or moving slowly, so that the game feels more realistic and challenging.

#### Acceptance Criteria

1. THE AI Companion System SHALL detect traffic congestion events from telemetry data when vehicle speed drops below 20 km/h on highways
2. WHEN a traffic jam is detected, THE AI Companion System SHALL spawn multiple AI trucks in close proximity ahead of the player
3. WHILE in a traffic jam, THE AI Companion System SHALL generate CB radio chatter from multiple AI drivers discussing the delay
4. THE AI Companion System SHALL generate co-driver commentary about the traffic situation within 30 seconds of entering congestion
5. WHEN traffic begins moving again, THE AI Companion System SHALL gradually despawn excess AI trucks to return to normal traffic density
6. THE AI Companion System SHALL simulate traffic jam causes including accidents, construction, and rush hour congestion
7. WHEN the player is stationary in traffic for more than 2 minutes, THE AI Companion System SHALL generate varied AI driver conversations to maintain immersion

### Requirement 13

**User Story:** As a truck driver, I want to witness and respond to crashes and road incidents, so that the driving experience feels dynamic and unpredictable.

#### Acceptance Criteria

1. THE AI Companion System SHALL randomly generate crash events on routes ahead of the player with configurable frequency
2. WHEN a crash event occurs ahead, THE AI Companion System SHALL announce the incident via CB radio from nearby AI drivers
3. WHEN the player approaches a crash scene, THE AI Companion System SHALL spawn stopped or damaged vehicles at the incident location
4. THE AI Companion System SHALL generate co-driver commentary reacting to visible crash scenes
5. WHEN a crash blocks the road, THE AI Companion System SHALL create a traffic jam event with appropriate AI truck spawning
6. THE AI Companion System SHALL generate navigation instructions to route around severe incidents when possible
7. THE AI Companion System SHALL clear crash scenes after the player passes by a distance of 2 kilometers
8. THE AI Companion System SHALL include incident types such as vehicle collisions, jackknifed trucks, and roadside breakdowns
