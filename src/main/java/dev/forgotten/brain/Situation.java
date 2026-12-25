package dev.forgotten.brain;

/** What the server currently knows about one player. Free of Minecraft types so it can be tested. */
public record Situation(boolean night, boolean forest, boolean underground, boolean indoors,
                        boolean sprinting, int companions, int light) {
}
