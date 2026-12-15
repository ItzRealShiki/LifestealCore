package de.itzrealshiki.farm.data;

import java.util.UUID;

public final class FarmerProfile {
    private final UUID uuid;
    private final int plotId;
    private int coins;
    private int plotX;
    private int plotZ;
    private int platformY;
    private boolean plotCreated;
    private boolean personalWorldInitialized;
    private boolean starterHoeReceived;
    private boolean tutorialSeen;
    private boolean landPrepared;

    public FarmerProfile(UUID uuid, int plotId, int coins, int plotX, int plotZ, int platformY,
                         boolean plotCreated, boolean personalWorldInitialized,
                         boolean starterHoeReceived, boolean tutorialSeen, boolean landPrepared) {
        this.uuid = uuid;
        this.plotId = plotId;
        this.coins = Math.max(0, coins);
        this.plotX = plotX;
        this.plotZ = plotZ;
        this.platformY = platformY;
        this.plotCreated = plotCreated;
        this.personalWorldInitialized = personalWorldInitialized;
        this.starterHoeReceived = starterHoeReceived;
        this.tutorialSeen = tutorialSeen;
        this.landPrepared = landPrepared;
    }

    public UUID getUuid() { return uuid; }
    public int getPlotId() { return plotId; }
    public int getCoins() { return coins; }
    public void addCoins(int amount) { coins = Math.max(0, coins + Math.max(0, amount)); }
    public boolean withdrawCoins(int amount) {
        if (amount < 0 || coins < amount) return false;
        coins -= amount;
        return true;
    }

    public int getPlotX() { return plotX; }
    public int getPlotZ() { return plotZ; }
    public int getPlatformY() { return platformY; }
    public boolean hasPlotCreated() { return plotCreated; }
    public void setPlot(int x, int z, int y) {
        plotX = x;
        plotZ = z;
        platformY = y;
        plotCreated = true;
    }

    public boolean isPersonalWorldInitialized() { return personalWorldInitialized; }
    public void setPersonalWorldInitialized(boolean value) { personalWorldInitialized = value; }

    public boolean hasStarterHoeReceived() { return starterHoeReceived; }
    public void setStarterHoeReceived(boolean value) { starterHoeReceived = value; }
    public boolean hasTutorialSeen() { return tutorialSeen; }
    public void setTutorialSeen(boolean value) { tutorialSeen = value; }
    public boolean isLandPrepared() { return landPrepared; }
    public void setLandPrepared(boolean value) { landPrepared = value; }
}
