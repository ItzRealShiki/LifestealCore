package de.itzrealshiki.raft.data;

public final class PlayerProfile {
    private final int originX;
    private final int originZ;
    private int thirst;
    private int hunger;
    private int raftBlocks;
    private boolean started;
    private boolean starterSuppliesChecked;

    public PlayerProfile(int originX, int originZ, int thirst, int hunger, int raftBlocks, boolean started) {
        this(originX, originZ, thirst, hunger, raftBlocks, started, false);
    }

    public PlayerProfile(int originX, int originZ, int thirst, int hunger, int raftBlocks,
                         boolean started, boolean starterSuppliesChecked) {
        this.originX = originX;
        this.originZ = originZ;
        this.thirst = thirst;
        this.hunger = hunger;
        this.raftBlocks = raftBlocks;
        this.started = started;
        this.starterSuppliesChecked = starterSuppliesChecked;
    }

    public int getOriginX() { return originX; }
    public int getOriginZ() { return originZ; }
    public int getThirst() { return thirst; }
    public void setThirst(int thirst) { this.thirst = Math.max(0, Math.min(100, thirst)); }
    public int getHunger() { return hunger; }
    public void setHunger(int hunger) { this.hunger = Math.max(0, Math.min(100, hunger)); }
    public int getRaftBlocks() { return raftBlocks; }
    public void addRaftBlocks(int amount) { raftBlocks = Math.max(0, raftBlocks + amount); }
    public boolean hasStarted() { return started; }
    public void setStarted(boolean started) { this.started = started; }
    public boolean hasStarterSuppliesChecked() { return starterSuppliesChecked; }
    public void setStarterSuppliesChecked(boolean checked) { this.starterSuppliesChecked = checked; }
}
