package de.itzrealshiki.raft.manage;

import de.itzrealshiki.raft.RaftSurvivalPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.SimpleFormatter;
import java.util.logging.Level;

public final class DiagnosticLog implements AutoCloseable {
    private final RaftSurvivalPlugin plugin;
    private final Path logFile;
    private final Handler handler;

    public DiagnosticLog(RaftSurvivalPlugin plugin) {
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
            System.err.println("[RaftSurvival] Could not write diagnostics.log: " + exception.getMessage());
        }
    }

    public void info(String message) {
        plugin.getLogger().info("[Manage] " + message);
    }

    public void warning(String message) {
        plugin.getLogger().warning("[Manage] " + message);
    }

    public void error(String message, Throwable throwable) {
        plugin.getLogger().log(Level.SEVERE, "[Manage] " + message, throwable);
    }

    public synchronized List<String> tail(int maximumLines) {
        if (!Files.isRegularFile(logFile)) {
            return List.of("Noch keine Warnungen oder Fehler protokolliert.");
        }
        try {
            List<String> lines = Files.readAllLines(logFile);
            int start = Math.max(0, lines.size() - Math.max(1, maximumLines));
            return new ArrayList<>(lines.subList(start, lines.size()));
        } catch (IOException exception) {
            return List.of("Diagnoseprotokoll konnte nicht gelesen werden: " + exception.getMessage());
        }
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
