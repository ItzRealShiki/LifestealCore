package de.itzrealshiki.raft.game;

import org.bukkit.Material;
import org.bukkit.HeightMap;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.Random;

public final class OceanWorldGenerator extends ChunkGenerator {
    private final int seaLevel;

    public OceanWorldGenerator(int seaLevel) {
        this.seaLevel = seaLevel;
    }

    @Override
    public void generateNoise(WorldInfo worldInfo, Random random, int chunkX, int chunkZ, ChunkData chunkData) {
        int minY = chunkData.getMinHeight();
        int maxY = chunkData.getMaxHeight();
        int waterTop = Math.min(seaLevel, maxY - 1);

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int worldX = chunkX * 16 + x;
                int worldZ = chunkZ * 16 + z;

                double broad = Math.sin(worldX * 0.026) * 2.2
                        + Math.cos(worldZ * 0.031) * 2.0
                        + Math.sin((worldX + worldZ) * 0.017) * 1.4;
                int seabedY = Math.max(minY + 10,
                        Math.min(waterTop - 8, waterTop - 18 + (int) Math.round(broad)));

                double patch = Math.sin(worldX * 0.115)
                        + Math.cos(worldZ * 0.103)
                        + Math.sin((worldX - worldZ) * 0.071);
                Material surface = surfaceMaterial(patch);

                for (int y = minY; y <= waterTop; y++) {
                    Material material;
                    if (y == minY) {
                        material = Material.DEEPSLATE;
                    } else if (y > seabedY) {
                        material = Material.WATER;
                    } else if (y == seabedY) {
                        material = surface;
                    } else if (y >= seabedY - 2) {
                        material = switch (surface) {
                            case SAND -> Material.SANDSTONE;
                            case GRAVEL -> Material.GRAVEL;
                            case CLAY -> Material.CLAY;
                            case MUD -> Material.DIRT;
                            default -> Material.DIRT;
                        };
                    } else if (y >= seabedY - 6) {
                        material = (y % 3 == 0) ? Material.GRAVEL : Material.STONE;
                    } else if (y <= minY + 7 || y < waterTop - 38) {
                        material = Material.DEEPSLATE;
                    } else {
                        material = Material.STONE;
                    }
                    chunkData.setBlock(x, y, z, material);
                }
            }
        }
    }

    /**
     * Paper invokes the bedrock stage after noise and surface generation.
     * Replace its bottom layer here as well, so no later generation stage
     * can reintroduce a bedrock floor over the custom ocean floor.
     */
    @Override
    public void generateBedrock(WorldInfo worldInfo, Random random, int chunkX, int chunkZ, ChunkData chunkData) {
        int bottomY = chunkData.getMinHeight();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                chunkData.setBlock(x, bottomY, z, Material.DEEPSLATE);
            }
        }
    }

    private Material surfaceMaterial(double patch) {
        if (patch > 1.35) return Material.GRAVEL;
        if (patch < -1.25) return Material.CLAY;
        if (patch > 0.55) return Material.MUD;
        return Material.SAND;
    }

    @Override
    public int getBaseHeight(WorldInfo worldInfo, Random random, int x, int z, HeightMap heightMap) {
        return Math.min(seaLevel + 1, worldInfo.getMaxHeight() - 1);
    }

    @Override public boolean shouldGenerateNoise() { return false; }
    @Override public boolean shouldGenerateSurface() { return false; }
    @Override public boolean shouldGenerateCaves() { return false; }
    @Override public boolean shouldGenerateDecorations() { return false; }
    @Override public boolean shouldGenerateMobs() { return false; }
    @Override public boolean shouldGenerateStructures() { return false; }
}
