package com.designpatterns.command;

/**
 * Command pattern — encapsulates a request as an object.
 */
public interface Command {
    void execute();
    void undo();
    String describe();
}
