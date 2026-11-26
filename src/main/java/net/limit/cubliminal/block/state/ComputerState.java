package net.limit.cubliminal.block.state;

import net.minecraft.util.StringIdentifiable;

public enum ComputerState implements StringIdentifiable {
    ON("on", true),
    OFF("off", false),
    DETERIORATED("deteriorated", false),
    BROKEN("broken", false);

    final String name;
    final boolean powered;
    ComputerState(String name, boolean powered) {
        this.name = name;
        this.powered = powered;
    }

    public boolean isPowered() {
        return powered;
    }

    @Override
    public String asString() {
        return name;
    }
}
