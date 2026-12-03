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
    FASTPLACE("FastPlace"),
    JESUS("Jesus"),
    NOFALL("NoFall"),
    TIMER("Timer"),
    BADPACKETS("BadPackets");

    private final String display;

    CheckType(String display) {
        this.display = display;
    }

    public String display() {
        return display;
    }
}
