package com.daylauncher.daylink.core.api;

public enum AcousticsMode {
    AUTO("AUTO", "Auto 3D"),
    CAVE("CAVE", "Cueva"),
    INDOOR("INDOOR", "Cerrado"),
    OUTDOOR("OUTDOOR", "Aire libre");

    public final String code;
    public final String label;

    AcousticsMode(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static AcousticsMode fromCode(String raw) {
        if (raw == null) return AUTO;
        for (AcousticsMode m : values()) {
            if (m.code.equalsIgnoreCase(raw.trim())) {
                return m;
            }
        }
        return AUTO;
    }
}
