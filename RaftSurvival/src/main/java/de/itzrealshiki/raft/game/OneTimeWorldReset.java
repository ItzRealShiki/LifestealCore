package de.itzrealshiki.raft.game;

import de.itzrealshiki.raft.RaftSurvivalPlugin;
import org.bukkit.Bukkit;
import org.bukkit.World;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.FileInputStream;
import java.util.Properties;
import java.util.List;
import java.util.Comparator;
import java.util.stream.Stream;

public final class OneTimeWorldReset {
    private final RaftSurvivalPlugin plugin;

    public OneTimeWorldReset(RaftSurvivalPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean run(String worldName) {
        if (!plugin.getConfig().getBoolean("world.reset-raft-world-once", true)) {
            plugin.getLogger().info("One-time RaftSurvival world reset is disabled in config.yml.");
            return true;
        }

        File marker = new File(plugin.getDataFolder(), "ocean-world-reset-0.3.1.done");
        if (marker.isFile()) {
            plugin.getLogger().info("One-time ocean world reset already completed; leaving all world data untouched.");
            return true;
        }

        try {
            World loaded = Bukkit.getWorld(worldName);
            if (loaded != null && !Bukkit.unloadWorld(loaded, false)) {
                plugin.getLogger().severe("Could not safely unload " + worldName
                        + ". Stop the server and ensure nobody is in that world, then restart.");
                return false;
            }

            File container = Bukkit.getWorldContainer().getCanonicalFile();
            File target = new File(container, worldName).getCanonicalFile();
            Path rootPath = container.toPath();
            Path targetPath = target.toPath();
            if (targetPath.equals(rootPath) || !targetPath.startsWith(rootPath)) {
                plugin.getLogger().severe("Refusing unsafe world path for reset: " + targetPath);
                return false;
            }

            if (isDefaultServerWorld(container, target)) {
                plugin.getLogger().severe("Refusing to reset '" + worldName
                        + "' because it is the server's main world, Nether or End. Change world.name to a dedicated RaftSurvival world.");
                return false;
            }

            deleteRecursively(targetPath);
            Files.deleteIfExists(new File(plugin.getDataFolder(), "profiles.yml").toPath());
            Files.deleteIfExists(new File(plugin.getDataFolder(), "teams.yml").toPath());

            Files.createDirectories(marker.toPath().getParent());
            Files.writeString(marker.toPath(),
                    "RaftSurvival 0.3.1 one-time reset completed for world: " + worldName + System.lineSeparator());

            plugin.getLogger().warning("One-time reset completed: deleted only the RaftSurvival ocean world '"
                    + worldName + "' plus RaftSurvival player/team progress.");
            plugin.getLogger().warning("The main world, Nether, End and worlds owned by other plugins were NOT touched.");
            return true;
        } catch (IOException exception) {
            plugin.getLogger().severe("One-time ocean world reset failed: " + exception.getMessage());
            return false;
        }
    }

    private boolean isDefaultServerWorld(File container, File target) throws IOException {
        File propertiesFile = new File(container, "server.properties");
        Properties properties = new Properties();
        if (propertiesFile.isFile()) {
            try (FileInputStream input = new FileInputStream(propertiesFile)) {
                properties.load(input);
            }
        }
        String levelName = properties.getProperty("level-name", "world").trim();
        List<String> protectedNames = List.of(levelName, levelName + "_nether", levelName + "_the_end");
        for (String protectedName : protectedNames) {
            if (new File(container, protectedName).getCanonicalFile().equals(target)) return true;
        }
        return false;
    }

    private void deleteRecursively(Path path) throws IOException {
        if (!Files.exists(path)) return;
        try (Stream<Path> paths = Files.walk(path)) {
            for (Path entry : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(entry);
            }
        }
    }
}
