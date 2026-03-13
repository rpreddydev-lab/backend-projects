package com.designpatterns.command;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

/**
 * Concrete commands that work on a simple in-memory document.
 */
@Slf4j
public class TextCommands {

    public static class AppendCommand implements Command {
        private final List<String> doc;
        private final String text;

        public AppendCommand(List<String> doc, String text) {
            this.doc = doc; this.text = text;
        }

        @Override public void execute() { doc.add(text); }
        @Override public void undo()    { if (!doc.isEmpty()) doc.remove(doc.size() - 1); }
        @Override public String describe() { return "Append: " + text; }
    }

    public static class ClearCommand implements Command {
        private final List<String> doc;
        private List<String> backup;

        public ClearCommand(List<String> doc) { this.doc = doc; }

        @Override public void execute() { backup = new ArrayList<>(doc); doc.clear(); }
        @Override public void undo()    { doc.addAll(backup); }
        @Override public String describe() { return "Clear document"; }
    }
}
