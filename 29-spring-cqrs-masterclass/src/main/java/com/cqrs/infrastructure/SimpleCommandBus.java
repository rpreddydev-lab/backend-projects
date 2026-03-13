package com.cqrs.infrastructure;

import com.cqrs.cqrs.Command;
import com.cqrs.cqrs.CommandBus;
import com.cqrs.cqrs.CommandHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * SimpleCommandBus — in-process synchronous CommandBus implementation.
 *
 * Discovers all CommandHandler beans at startup and builds a registry
 * keyed by command type. Dispatching is O(1) map lookup.
 *
 * For production systems this could be replaced with:
 *   - A Kafka-backed async command bus
 *   - Axon Framework's CommandGateway
 *   - A distributed command router
 */
@Component
public class SimpleCommandBus implements CommandBus {

    private static final Logger log = LoggerFactory.getLogger(SimpleCommandBus.class);

    private final Map<Class<?>, CommandHandler<Command>> registry = new HashMap<>();

    /**
     * Spring injects all CommandHandler beans; we register each by command type.
     * The raw-type cast is intentional — handlers self-report their command type.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public SimpleCommandBus(List<CommandHandler> handlers) {
        for (CommandHandler handler : handlers) {
            Class<?> commandType = handler.getCommandType();
            registry.put(commandType, handler);
            log.info("Registered CommandHandler {} for {}", handler.getClass().getSimpleName(), commandType.getSimpleName());
        }
    }

    @Override
    public void dispatch(Command command) {
        Class<?> type = command.getClass();
        CommandHandler<Command> handler = registry.get(type);
        if (handler == null) {
            throw new IllegalStateException("No CommandHandler registered for " + type.getSimpleName());
        }
        log.debug("Dispatching {} to {}", type.getSimpleName(), handler.getClass().getSimpleName());
        handler.handle(command);
    }
}
