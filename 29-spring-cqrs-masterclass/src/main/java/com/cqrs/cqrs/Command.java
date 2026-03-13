package com.cqrs.cqrs;

/**
 * Marker interface for all Command objects.
 *
 * Commands express intent to change state.
 * Naming convention: imperative verb + noun (e.g. PlaceOrderCommand, CancelOrderCommand).
 * A command should be processed by EXACTLY ONE CommandHandler.
 */
public interface Command {
}
