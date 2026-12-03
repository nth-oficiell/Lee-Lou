package com.nthcore.anticheat;

/** Categories de triche suivies par l'anti-triche heuristique. */
public enum CheckType {

    FLY("Fly"),
    SPEED("Speed"),
    REACH("Reach"),
    KILLAURA("KillAura"),
    AUTOCLICKER("AutoClicker"),
    FASTBREAK("FastBreak"),
    NUKER("Nuker"),
    SCAFFOLD("Scaffold"),
    NOFALL("NoFall");

    private final String display;

    CheckType(String display) {
        this.display = display;
    }

    public String display() {
        return display;
    }
}
