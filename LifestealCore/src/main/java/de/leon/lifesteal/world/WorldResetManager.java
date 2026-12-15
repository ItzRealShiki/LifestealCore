package de.leon.lifesteal.world;

import de.leon.lifesteal.LifestealCore;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class WorldResetManager {
    private static final String REQUIRED_CONFIRMATION = "RESET_CONFIGURED_WORLDS";
    private final LifestealCore plugin;
    private final File stateFile;
    private String currentStatus = "Not configured";

    public WorldResetManager(LifestealCore plugin) {
        this.plugin=plugin;
        this.stateFile=new File(plugin.getDataFolder(),"world-reset.yml");
    }

    public String status() { return currentStatus; }

    public void runConfiguredReset() {
        YamlConfiguration state=YamlConfiguration.loadConfiguration(stateFile);
        if(state.getBoolean("completed",false)) {
            currentStatus="Already completed";
            return;
        }
        if(!plugin.getConfig().getBoolean("world-reset.enabled",false)) {
            currentStatus="Disabled (safe default)";
            return;
        }
        String confirmation=plugin.getConfig().getString("world-reset.confirmation","");
        if(!REQUIRED_CONFIRMATION.equals(confirmation)) {
            currentStatus="Blocked: confirmation phrase is missing";
            plugin.getLogger().warning("World reset is enabled but not confirmed. No worlds were changed.");
            return;
        }
        List<String> worlds=plugin.getConfig().getStringList("world-reset.worlds");
        if(worlds.isEmpty()) {
            currentStatus="No worlds configured";
            plugin.getLogger().warning("World reset was enabled but world-reset.worlds is empty. Nothing was deleted.");
            return;
        }
        currentStatus="Scheduled";
        Bukkit.getScheduler().runTaskLater(plugin,()->reset(worlds),40L);
    }

    private void reset(List<String> configured) {
        List<String> completed=new ArrayList<>();
        List<String> skipped=new ArrayList<>();
        String primary=Bukkit.getWorlds().isEmpty()?"":Bukkit.getWorlds().get(0).getName();
        List<String> keep=new ArrayList<>(plugin.getConfig().getStringList("world-reset.keep-worlds"));
        if(!primary.isBlank()&&!keep.contains(primary))keep.add(primary);
        keep.add("world_nether");keep.add("world_the_end");
        Path root=Bukkit.getWorldContainer().toPath().toAbsolutePath().normalize();
        Path backupRoot=new File(plugin.getDataFolder(),"world-reset-backups").toPath();
        try { Files.createDirectories(backupRoot); }
        catch(IOException e){currentStatus="Failed: could not create backup directory";plugin.getLogger().severe(currentStatus+": "+e.getMessage());return;}

        for(String name:configured) {
            if(name==null||!name.matches("[A-Za-z0-9._-]{1,64}")||name.contains("..")) { skipped.add(String.valueOf(name));continue; }
            if(keep.stream().anyMatch(k->k.equalsIgnoreCase(name))) { skipped.add(name+" (protected)");continue; }
            Path folder=root.resolve(name).normalize();
            if(!folder.startsWith(root)||!Files.isDirectory(folder)) { skipped.add(name+" (not found)");continue; }
            World loaded=Bukkit.getWorld(name);
            if(loaded!=null) {
                if(loaded.getEnvironment()!=World.Environment.NORMAL) { skipped.add(name+" (dimension protected)");continue; }
                if(!Bukkit.unloadWorld(loaded,true)) { skipped.add(name+" (could not unload)");continue; }
            }
            if(plugin.getConfig().getBoolean("world-reset.backup-before-delete",true)) {
                String stamp=DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss",Locale.ROOT).withZone(java.time.ZoneOffset.UTC).format(Instant.now());
                Path backup=backupRoot.resolve(name+"-"+stamp);
                try { copyTree(folder,backup); }
                catch(IOException e){skipped.add(name+" (backup failed: "+e.getMessage()+")");continue;}
            }
            try {
                deleteTree(folder);
                if(plugin.getConfig().getBoolean("world-reset.recreate-empty-world",true)) {
                    World created=new WorldCreator(name).createWorld();
                    if(created==null) { skipped.add(name+" (deleted; recreation failed)");continue; }
                }
                completed.add(name);
                plugin.getLogger().warning("One-time world reset completed for configured world '"+name+"'.");
            } catch(IOException e) {
                skipped.add(name+" (delete failed: "+e.getMessage()+")");
            }
        }

        YamlConfiguration state=new YamlConfiguration();
        state.set("completed",true);
        state.set("completed-at",System.currentTimeMillis());
        state.set("reset-worlds",completed);
        state.set("skipped-worlds",skipped);
        try { state.save(stateFile); }
        catch(IOException e){currentStatus="Reset ran, but state could not be saved: "+e.getMessage();plugin.getLogger().severe(currentStatus);return;}
        currentStatus="Completed once ("+completed.size()+" reset, "+skipped.size()+" skipped)";
        plugin.getLogger().warning("One-time world reset: "+currentStatus+". Backups: "+backupRoot.toAbsolutePath());
    }

    private static void copyTree(Path source,Path target)throws IOException {
        Files.walkFileTree(source,new java.nio.file.SimpleFileVisitor<>() {
            @Override public java.nio.file.FileVisitResult preVisitDirectory(Path dir,java.nio.file.attribute.BasicFileAttributes attrs)throws IOException{
                Files.createDirectories(target.resolve(source.relativize(dir)));return java.nio.file.FileVisitResult.CONTINUE;
            }
            @Override public java.nio.file.FileVisitResult visitFile(Path file,java.nio.file.attribute.BasicFileAttributes attrs)throws IOException{
                Files.copy(file,target.resolve(source.relativize(file)),StandardCopyOption.COPY_ATTRIBUTES);return java.nio.file.FileVisitResult.CONTINUE;
            }
        });
    }

    private static void deleteTree(Path path)throws IOException {
        if(!Files.exists(path))return;
        Files.walkFileTree(path,new java.nio.file.SimpleFileVisitor<>() {
            @Override public java.nio.file.FileVisitResult visitFile(Path file,java.nio.file.attribute.BasicFileAttributes attrs)throws IOException{
                Files.delete(file);return java.nio.file.FileVisitResult.CONTINUE;
            }
            @Override public java.nio.file.FileVisitResult postVisitDirectory(Path dir,IOException error)throws IOException{
                if(error!=null)throw error;Files.delete(dir);return java.nio.file.FileVisitResult.CONTINUE;
            }
        });
    }
}
