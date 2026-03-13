package com.cqrs.cqrs;

/**
 * CommandHandler — processes a single type of Command.
 *
 * Each command must have exactly ONE handler registered in the CommandBus.
 * The handler is responsible for:
 *  1. Validating the command (business rules)
 *  2. Loading the aggregate from the write store
 *  3. Mutating the aggregate state
 *  4. Persisting the aggregate
 *  5. Publishing resulting domain events
 *
 * @param <C> the Command type this handler processes
 */
public interface CommandHandler<C extends Command> {

    void handle(C command);

    Class<C> getCommandType();
}
