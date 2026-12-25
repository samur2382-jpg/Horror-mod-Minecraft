package dev.forgotten.brain;

import java.util.HashMap;
import java.util.Map;

/** Persistent memory the creature keeps about one player. All times are seconds of play. */
public class PlayerProfile {
    public double menace;
    public long played;
    public long nextEvent;
    public long lastHunt = -100_000;
    public long lastBody = -100_000;
    public int encounters;
    public int timesSpotted;
    /** Visits per 16x16 cell, key "dimension:x:z". */
    public Map<String, Integer> haunts = new HashMap<>();
    /** Seconds spent indoors per cell: the highest one is treated as home. */
    public Map<String, Integer> shelters = new HashMap<>();

    public void remember(String cell, boolean indoors) {
        haunts.merge(cell, 1, Integer::sum);
        if (indoors) shelters.merge(cell, 1, Integer::sum);
        if (haunts.size() > 400) haunts.values().removeIf(v -> v < 20);
    }

    public boolean knows(String cell) { return haunts.getOrDefault(cell, 0) > 120; }

    public String home() {
        return shelters.entrySet().stream().filter(e -> e.getValue() > 300)
                .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }
}
