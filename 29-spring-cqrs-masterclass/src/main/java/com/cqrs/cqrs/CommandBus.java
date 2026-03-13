package com.cqrs.cqrs;

/**
 * CommandBus — routes a Command to its single registered CommandHandler.
 *
 * The CommandBus is the entry point for the command side of CQRS.
 * It decouples the caller (controller) from the handler (business logic),
 * making it easy to add cross-cutting concerns like:
 *   - validation middleware
 *   - logging / auditing
 *   - transaction wrapping
 *   - command deduplication
 */
public interface CommandBus {

    /**
     * Dispatch a command to its handler.
     * Throws IllegalStateException if no handler is registered.
     */
    void dispatch(Command command);
}
