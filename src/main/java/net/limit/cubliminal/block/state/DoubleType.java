package net.limit.cubliminal.block.state;

import net.minecraft.util.StringIdentifiable;

public enum DoubleType implements StringIdentifiable {
    SINGLE("single"),
    DOUBLE("double");

    final String asString;
    DoubleType(String asString) {
        this.asString = asString;
    }

    @Override
    public String asString() {
        return this.asString;
    }
}
