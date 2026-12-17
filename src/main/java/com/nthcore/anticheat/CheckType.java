package com.nthcore.anticheat;

/** Categories de triche suivies par l'anti-triche Matrix. */
public enum CheckType {

    FLY("Fly"),
    SPEED("Speed"),
    REACH("Reach"),
    KILLAURA("KillAura"),
    HITBOX("Hitbox"),
    AUTOCLICKER("AutoClicker"),
    VELOCITY("Velocity"),
    FASTBREAK("FastBreak"),
    NUKER("Nuker"),
    SCAFFOLD("Scaffold"),
    FASTPLACE("FastPlace"),
    JESUS("Jesus"),
    NOFALL("NoFall"),
    TIMER("Timer"),
    BADPACKETS("BadPackets"),
    KILLCHAIN("KillChain");

    private final String display;

    CheckType(String display) {
        this.display = display;
    }

    public String display() {
        return display;
    }
}
