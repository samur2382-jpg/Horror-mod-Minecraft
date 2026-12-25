import dev.forgotten.brain.*;
import java.util.*;

public class BrainTest {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); System.out.println("OK  " + what); }

    public static void main(String[] args) {
        var tuning = Brain.Tuning.defaults();
        var forestNight = new Situation(true, true, false, false, false, 0, 4);
        var p = new PlayerProfile();
        var random = new Random(7);
        Map<Action, Integer> seen = new EnumMap<>(Action.class);
        long firstEvent = -1, firstHunt = -1, lastHunt = -100_000, minGap = Long.MAX_VALUE;
        for (int i = 0; i < 40 * 3600; i++) {
            Action a = Brain.think(p, forestNight, tuning, random);
            if (a == Action.NONE) continue;
            seen.merge(a, 1, Integer::sum);
            if (firstEvent < 0) firstEvent = p.played;
            if (a == Action.HUNT) {
                if (firstHunt < 0) firstHunt = p.played; else minGap = Math.min(minGap, p.played - lastHunt);
                lastHunt = p.played;
            }
        }
        int events = seen.values().stream().mapToInt(Integer::intValue).sum();
        System.out.println(seen + " events/h=" + events / 40.0 + " firstHunt(min)=" + firstHunt / 60);
        check(firstEvent >= tuning.graceSeconds(), "quiet during grace period");
        check(firstHunt > 3600, "no hunt in the first hour even in the worst case");
        check(minGap >= tuning.huntCooldown(), "hunt cooldown respected");
        check(events / 40.0 < 20, "events stay rare");
        var inside = new Situation(true, true, false, true, false, 0, 12);
        p.menace = 100; p.lastHunt = -100_000;
        for (int i = 0; i < 5000; i++) {
            Action a = Brain.choose(p, inside, tuning, random);
            if (a == Action.HUNT || a == Action.STALK || a == Action.WATCH) throw new AssertionError("body indoors: " + a);
        }
        check(true, "no hunt, stalk or watch while indoors");
        Brain.onCaught(p);
        check(p.menace == 75 && p.nextEvent >= p.played + 900, "recovery time after being caught");
    }
}
