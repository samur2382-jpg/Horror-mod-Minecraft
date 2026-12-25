package dev.forgotten.brain;

public enum Phase {
    DORMANT(0), OBSERVE(3), MANIPULATE(18), STALK(38), HUNT(62);

    public final double threshold;

    Phase(double threshold) { this.threshold = threshold; }

    public static Phase of(double menace) {
        Phase result = DORMANT;
        for (Phase p : values()) if (menace >= p.threshold) result = p;
        return result;
    }
}
