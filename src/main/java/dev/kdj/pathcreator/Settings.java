package dev.kdj.pathcreator;

public final class Settings {
    public enum Crossing { AUTO, GARDEN_BRIDGE, ARCHED_BRIDGE, STEPPING_STONES, DOCK, PLANKS }
    public int style = 0;
    public int width = 3;     // 1..9
    public int curve = 2;     // 0..4
    public int decoration = 2; // 0..3
    public int edges = 2;     // 0..3
    public int lights = 1;    // 0..3
    public long seed = 1;
    public boolean avoidTrees = true;
    public Crossing crossing = Crossing.AUTO;
}
