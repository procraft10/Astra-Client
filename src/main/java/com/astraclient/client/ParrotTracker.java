package com.astraclient.client;

import java.util.HashSet;
import java.util.Set;

public final class ParrotTracker {
    private static final ParrotTracker INSTANCE = new ParrotTracker();
    private String targetPlayer;
    private boolean active;
    private final Set<String> pendingEchos = new HashSet<>();

    private ParrotTracker() {}

    public static ParrotTracker getInstance() {
        return INSTANCE;
    }

    public void setTarget(String name) {
        this.targetPlayer = name;
        this.active = name != null && !name.isEmpty() && !name.equalsIgnoreCase("off");
    }

    public void disable() {
        this.active = false;
        this.targetPlayer = null;
        pendingEchos.clear();
    }

    public boolean isActive() {
        return active;
    }

    public String getTarget() {
        return targetPlayer;
    }

    public void markEcho(String content) {
        pendingEchos.add(content);
    }

    public boolean isEcho(String content) {
        return pendingEchos.contains(content);
    }

    public void clearEcho(String content) {
        pendingEchos.remove(content);
    }
}
