package de.itzrealshiki.raft.fishing;

import de.itzrealshiki.raft.RaftSurvivalPlugin;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class FishCatalog {

    private final RaftSurvivalPlugin plugin;
    private final List<FishSpecies> species = List.of(
            new FishSpecies("silberflosse", "Silberflosse", Material.COD, "Gewöhnlich", 300,
                    "Ein kleiner, silbrig glänzender Schwarmfisch.", NamedTextColor.WHITE),
            new FishSpecies("sonnenbarsch", "Sonnenbarsch", Material.TROPICAL_FISH, "Gewöhnlich", 240,
                    "Seine Schuppen schimmern goldgelb im Sonnenlicht.", NamedTextColor.YELLOW),
            new FishSpecies("blauflitzer", "Blauflitzer", Material.SALMON, "Ungewöhnlich", 160,
                    "Ein schneller Fisch aus den offenen Gewässern.", NamedTextColor.AQUA),
            new FishSpecies("korallenkoi", "Korallen-Koi", Material.TROPICAL_FISH, "Ungewöhnlich", 115,
                    "Ein farbenfroher Fisch, der in warmen Strömungen lebt.", NamedTextColor.LIGHT_PURPLE),
            new FishSpecies("glasaal", "Glas-Aal", Material.COD, "Selten", 75,
                    "Fast durchsichtig – im Wasser kaum zu erkennen.", NamedTextColor.WHITE),
            new FishSpecies("mondflosse", "Mondflosse", Material.SALMON, "Selten", 48,
                    "Seine Flossen leuchten in mondlosen Nächten.", NamedTextColor.BLUE),
            new FishSpecies("daemmerrochen", "Dämmerrochen", Material.TROPICAL_FISH, "Episch", 24,
                    "Ein ruhiger Rochen aus den tiefen Strömungen.", NamedTextColor.LIGHT_PURPLE),
            new FishSpecies("tiefenhecht", "Tiefenhecht", Material.PUFFERFISH, "Episch", 14,
                    "Ein kräftiger Fisch, der selten an die Oberfläche kommt.", NamedTextColor.DARK_PURPLE),
            new FishSpecies("sternfisch", "Sternfisch", Material.TROPICAL_FISH, "Legendär", 7,
                    "Seine Muster erinnern an einen Sternenhimmel.", NamedTextColor.GOLD),
            new FishSpecies("kronenfisch", "Kronenfisch", Material.PUFFERFISH, "Mythisch", 2,
                    "Ein sagenumwobener Fang, den kaum jemand je gesehen hat.", NamedTextColor.GOLD)
    );

    public FishCatalog(RaftSurvivalPlugin plugin) {
        this.plugin = plugin;
    }

    public ItemStack roll() {
        int totalWeight = species.stream().mapToInt(FishSpecies::weight).sum();
        int roll = ThreadLocalRandom.current().nextInt(totalWeight);
        for (FishSpecies fish : species) {
            roll -= fish.weight();
            if (roll < 0) {
                return plugin.items().createFish(fish);
            }
        }
        return plugin.items().createFish(species.getFirst());
    }

    public FishSpecies find(String id) {
        return species.stream().filter(fish -> fish.id().equalsIgnoreCase(id)).findFirst().orElse(null);
    }

    public List<FishSpecies> all() {
        return species;
    }

    public record FishSpecies(
            String id,
            String name,
            Material material,
            String rarity,
            int weight,
            String description,
            NamedTextColor color
    ) {
    }
}
