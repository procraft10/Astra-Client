package com.astraclient.rotation;

public enum RotationMode {
    OFF,
    SILENT,
    CHANGELOOK;

    @Override
    public String toString() {
        return switch (this) {
            case OFF -> "Off";
            case SILENT -> "Silent";
            case CHANGELOOK -> "ChangeLook";
        };
    }
}
