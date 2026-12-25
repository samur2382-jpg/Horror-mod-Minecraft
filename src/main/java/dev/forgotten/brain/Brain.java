package dev.forgotten.brain;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** Decides, once per second and per player, whether anything happens at all. Usually nothing does. */
public final class Brain {
    private Brain() {}

    public record Tuning(long graceSeconds, double frequency, double menaceGain, long huntCooldown) {
        public static Tuning defaults() { return new Tuning(900, 1.0, 1.0, 2400); }
    }

    private record Choice(Action action, double weight) {}

    public static Action think(PlayerProfile p, Situation s, Tuning t, RandomGenerator random) {
        p.played++;
        grow(p, s, t);
        if (p.played < t.graceSeconds()) return Action.NONE;
        if (p.nextEvent == 0) p.nextEvent = p.played + pause(p, s, t, random);
        if (p.played < p.nextEvent) return Action.NONE;

        Action action = choose(p, s, t, random);
        p.nextEvent = p.played + pause(p, s, t, random);
        if (action == Action.HUNT) {
            p.lastHunt = p.played;
            // After a hunt there is always real silence.
            p.nextEvent += 600;
        }
        if (action == Action.HUNT || action == Action.STALK || action == Action.WATCH) p.lastBody = p.played;
        return action;
    }

    static void grow(PlayerProfile p, Situation s, Tuning t) {
        double perSecond = 0.004; // about 15 per hour just by existing in the world
        if (s.night()) perSecond += 0.004;
        if (s.forest()) perSecond += 0.003;
        if (s.underground()) perSecond += 0.001;
        if (s.companions() > 0) perSecond *= 0.7;
        p.menace = Math.min(100, p.menace + perSecond * t.menaceGain());
    }

    /** Seconds until the next event. Irregular on purpose, sometimes very long. */
    static long pause(PlayerProfile p, Situation s, Tuning t, RandomGenerator random) {
        double base = 45 + -Math.log(1 - random.nextDouble()) * 170;
        if (random.nextDouble() < 0.12) base += 600 + random.nextInt(900);
        base *= 1.25 - p.menace / 200.0;
        if (!s.night()) base *= 1.7;
        base *= 1 + 0.35 * Math.min(s.companions(), 3);
        return Math.max(25, Math.round(base / Math.max(0.1, t.frequency())));
    }

    public static Action choose(PlayerProfile p, Situation s, Tuning t, RandomGenerator random) {
        Phase phase = Phase.of(p.menace);
        if (phase == Phase.DORMANT) return Action.NONE;
        List<Choice> c = new ArrayList<>();
        boolean outside = !s.indoors() && !s.underground();

        if (outside) {
            add(c, Action.WATCH, s.forest() ? 6 : 2.5);
            add(c, Action.BRANCH, s.forest() ? 5 : 1);
        }
        add(c, Action.NONE, 2);
        if (phase.ordinal() >= Phase.MANIPULATE.ordinal()) {
            add(c, Action.DISTANT_STEPS, 3);
            add(c, Action.BREATH, s.night() || s.underground() ? 2 : 0.5);
            add(c, Action.WHISPER, s.night() ? 1.5 : 0.3);
            add(c, Action.SCREAM, outside && s.night() ? 0.8 : 0.1);
            add(c, Action.MIMIC, s.companions() == 0 ? 1.5 : 2.5);
            add(c, Action.DOOR, s.indoors() ? 4 : 0.5);
            add(c, Action.FLICKER, s.indoors() || s.underground() || s.light() > 7 ? 2.5 : 0.5);
            add(c, Action.PHANTOM, s.night() ? 1.2 : 0.3);
        }
        if (phase.ordinal() >= Phase.STALK.ordinal() && !s.indoors()) {
            add(c, Action.STALK, s.night() || s.underground() ? 3.5 : 0.7);
        }
        if (phase == Phase.HUNT && s.night() && outside && s.companions() < 3
                && p.played - p.lastHunt >= t.huntCooldown()) {
            add(c, Action.HUNT, s.forest() ? 2.5 : 1);
        }

        double total = c.stream().mapToDouble(Choice::weight).sum();
        double roll = random.nextDouble() * total;
        for (Choice choice : c) {
            roll -= choice.weight();
            if (roll <= 0) return choice.action();
        }
        return Action.NONE;
    }

    private static void add(List<Choice> c, Action a, double w) { c.add(new Choice(a, w)); }

    /** The player looked straight at it: it learns, and grows bolder. */
    public static void onSpotted(PlayerProfile p) {
        p.timesSpotted++;
        p.menace = Math.min(100, p.menace + 1.5);
    }

    public static void onCaught(PlayerProfile p) {
        p.encounters++;
        p.menace = Math.max(Phase.MANIPULATE.threshold, p.menace - 25);
        p.nextEvent = p.played + 900;
    }

    public static void onEscaped(PlayerProfile p) {
        p.encounters++;
        p.menace = Math.max(Phase.STALK.threshold, p.menace - 10);
    }
}
