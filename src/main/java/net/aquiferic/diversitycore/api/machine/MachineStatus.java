package net.aquiferic.diversitycore.api.machine;

import net.minecraft.util.StringRepresentable;

/** World model status. A logic implementation can report status independently of menu progress. */
public enum MachineStatus implements StringRepresentable {
    IDLE("idle"), RUNNING("run"), PAUSED("pause"), ERROR("err");

    private final String name;

    MachineStatus(String name) { this.name = name; }

    @Override
    public String getSerializedName() { return name; }
}
