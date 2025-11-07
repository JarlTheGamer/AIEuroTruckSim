/**
 * Dialogue generation system for the ETS2 AI Companion.
 * 
 * <p>This package provides components for generating contextual AI dialogue using Ollama:
 * <ul>
 *   <li>{@link com.ets2companion.dialogue.DialogueGenerator} - HTTP client for Ollama API</li>
 *   <li>{@link com.ets2companion.dialogue.PromptBuilder} - Builds system and user prompts</li>
 *   <li>{@link com.ets2companion.dialogue.ConversationHistory} - Manages conversation context</li>
 *   <li>{@link com.ets2companion.dialogue.FallbackResponses} - Pre-defined responses for fallback</li>
 *   <li>{@link com.ets2companion.dialogue.DialogueService} - High-level service with error handling</li>
 * </ul>
 * 
 * <p>The dialogue generation flow:
 * <ol>
 *   <li>Game event triggers dialogue request</li>
 *   <li>PromptBuilder creates system and user prompts with event context</li>
 *   <li>DialogueGenerator sends prompts to Ollama with conversation history</li>
 *   <li>Generated text is returned and added to conversation history</li>
 *   <li>If Ollama is unavailable, FallbackResponses provides pre-defined text</li>
 * </ol>
 * 
 * <p>Example usage:
 * <pre>{@code
 * DialogueService service = new DialogueService("http://localhost:11434", "llama3.1:3b");
 * 
 * String dialogue = service.generateDialogue(
 *     "Co-Driver",
 *     "friendly, chatty, safety-conscious",
 *     collisionEvent,
 *     telemetryData
 * );
 * 
 * System.out.println(dialogue);  // "Whoa! You okay? That was a pretty good hit."
 * }</pre>
 * 
 * @since 1.0.0
 */
package com.ets2companion.dialogue;
