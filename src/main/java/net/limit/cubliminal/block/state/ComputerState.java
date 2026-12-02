package net.limit.cubliminal.block.state;

import net.minecraft.util.StringIdentifiable;

public enum ComputerState implements StringIdentifiable {
    ON("on"),
    OFF("off"),
    DAMAGED("damaged"),
    DESTROYED("destroyed");

    final String name;
    ComputerState(String name) {
        this.name = name;
    }

    public boolean isPowered() {
        return this == ON;
    }

    @Override
    public String asString() {
        return name;
    }
}
