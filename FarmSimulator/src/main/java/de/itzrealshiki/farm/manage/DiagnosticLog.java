package de.itzrealshiki.farm.manage;

import de.itzrealshiki.farm.FarmSimulatorPlugin;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.SimpleFormatter;

public final class DiagnosticLog implements AutoCloseable {
    private final FarmSimulatorPlugin plugin;
    private final Path logFile;
    private final Handler handler;

    public DiagnosticLog(FarmSimulatorPlugin plugin) {
        this.plugin = plugin;
        this.logFile = plugin.getDataFolder().toPath().resolve("logs").resolve("diagnostics.log");
        this.handler = new Handler() {
            private final SimpleFormatter formatter = new SimpleFormatter();

            @Override
            public void publish(LogRecord record) {
                if (record == null || record.getLevel().intValue() < Level.WARNING.intValue()) return;
                append(formatter.format(record));
            }

            @Override public void flush() { }
            @Override public void close() { }
        };
        plugin.getLogger().addHandler(handler);
    }

    private synchronized void append(String text) {
        try {
            Files.createDirectories(logFile.getParent());
            Files.writeString(logFile, text + System.lineSeparator(),
                    StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND);
        } catch (IOException exception) {
            System.err.println("[FarmSimulator] Could not write diagnostics.log: " + exception.getMessage());
        }
    }

    public void info(String message) {
        plugin.getLogger().info("[Manage] " + message);
    }

    public void error(String message, Throwable throwable) {
        plugin.getLogger().log(Level.SEVERE, "[Manage] " + message, throwable);
    }

    public synchronized List<String> tail(int maximumLines) {
        int limit = Math.max(1, maximumLines);
        Deque<String> combined = new ArrayDeque<>();

        if (Files.isRegularFile(logFile)) {
            try {
                List<String> ownLines = Files.readAllLines(logFile);
                int start = Math.max(0, ownLines.size() - limit);
                for (String line : ownLines.subList(start, ownLines.size())) {
                    appendBounded(combined, "[FarmSimulator] " + line, limit * 3);
                }
            } catch (IOException exception) {
                appendBounded(combined, "diagnostics.log could not be read: " + exception.getMessage(), limit * 3);
            }
        }

        Path serverLog = plugin.getServer().getWorldContainer().toPath().resolve("logs").resolve("latest.log");
        if (Files.isRegularFile(serverLog)) {
            try (BufferedReader reader = Files.newBufferedReader(serverLog)) {
                String line;
                int captureStackLines = 0;
                while ((line = reader.readLine()) != null) {
                    boolean relevant = line.contains("FarmSimulator")
                            || line.contains("SEVERE")
                            || line.contains("/ERROR")
                            || line.contains(" ERROR ")
                            || line.contains("Exception")
                            || line.contains("Could not pass event");
                    if (relevant || (captureStackLines > 0 && line.stripLeading().startsWith("at "))) {
                        appendBounded(combined, "[Paper] " + line, limit * 3);
                        if (line.contains("Exception") || line.contains("SEVERE")
                                || line.contains("Could not pass event")) captureStackLines = 8;
                        else if (captureStackLines > 0) captureStackLines--;
                    } else if (captureStackLines > 0 && !line.isBlank()) {
                        appendBounded(combined, "[Paper] " + line, limit * 3);
                        captureStackLines--;
                    }
                }
            } catch (IOException exception) {
                appendBounded(combined, "latest.log could not be read: " + exception.getMessage(), limit * 3);
            }
        }

        if (combined.isEmpty()) return List.of("No warnings or errors have been recorded yet.");
        List<String> all = new ArrayList<>(combined);
        int start = Math.max(0, all.size() - limit);
        return new ArrayList<>(all.subList(start, all.size()));
    }

    private void appendBounded(Deque<String> lines, String line, int capacity) {
        lines.addLast(line);
        while (lines.size() > capacity) lines.removeFirst();
    }

    public Path file() {
        return logFile;
    }

    @Override
    public void close() {
        plugin.getLogger().removeHandler(handler);
        handler.close();
    }
}
