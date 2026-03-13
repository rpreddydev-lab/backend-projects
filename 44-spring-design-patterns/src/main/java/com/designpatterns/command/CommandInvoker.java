package com.designpatterns.command;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Command invoker — maintains command history for undo support.
 */
@Slf4j
@RequiredArgsConstructor
public class CommandInvoker {

    private final Deque<Command> history = new ArrayDeque<>();

    public void executeCommand(Command command) {
        command.execute();
        history.push(command);
        log.info("[Invoker] Executed: {}", command.describe());
    }

    public void undoLast() {
        if (history.isEmpty()) { log.warn("[Invoker] Nothing to undo"); return; }
        Command last = history.pop();
        last.undo();
        log.info("[Invoker] Undone: {}", last.describe());
    }

    public int historySize() { return history.size(); }
}
