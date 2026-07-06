package com.astraclient.client;

import com.astraclient.module.impl.misc.ClientSpooferModule;

public final class ProtocolManager {
    private static final ProtocolManager instance = new ProtocolManager();
    private int protocolVersion = -1; // -1 = use default (no spoof)

    private ProtocolManager() {}

    public static ProtocolManager getInstance() { return instance; }

    public void setProtocol(int version) { this.protocolVersion = version; }
    public int getProtocol() { return protocolVersion; }

    public boolean shouldSpoof() {
        return protocolVersion > 0;
    }

    public boolean isBrandSpoofEnabled() {
        ClientSpooferModule mod = ClientSpooferModule.getInstance();
        return mod != null && mod.shouldSpoof();
    }

    public String getSpoofedBrand() {
        ClientSpooferModule mod = ClientSpooferModule.getInstance();
        if (mod != null) return mod.getSpoofedBrand();
        return "vanilla";
    }
}
