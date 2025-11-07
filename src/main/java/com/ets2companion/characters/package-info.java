/**
 * Character system for AI companions in ETS2.
 * 
 * <p>This package contains the character classes that represent different AI personalities
 * in the game, including the dispatcher, co-driver, navigator, and AI truck drivers.
 * Each character has a unique voice profile, personality, and responds to specific game events.</p>
 * 
 * <p>The {@link com.ets2companion.characters.CharacterManager} orchestrates all character
 * interactions and implements a priority system to prevent overlapping dialogue.</p>
 * 
 * <h2>Character Types:</h2>
 * <ul>
 *   <li>{@link com.ets2companion.characters.Dispatcher} - Handles job-related events</li>
 *   <li>{@link com.ets2companion.characters.CoDriver} - Provides driving commentary and safety warnings</li>
 *   <li>{@link com.ets2companion.characters.Navigator} - Gives turn-by-turn navigation instructions</li>
 *   <li>{@link com.ets2companion.characters.AIDriver} - Represents other truck drivers for CB radio chatter</li>
 * </ul>
 * 
 * @since 1.0
 */
package com.ets2companion.characters;
