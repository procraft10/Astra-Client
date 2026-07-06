package com.astraclient.module.setting;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ListSetting extends Setting<Set<String>> {
    private final List<String> allOptions;

    public ListSetting(String name, List<String> allOptions, List<String> defaults) {
        super(name, new HashSet<>(defaults));
        this.allOptions = List.copyOf(allOptions);
    }

    public ListSetting(String name, List<String> allOptions, List<String> defaults, String description) {
        super(name, new HashSet<>(defaults), description);
        this.allOptions = List.copyOf(allOptions);
    }

    public List<String> allOptions() { return allOptions; }

    public boolean isSelected(String option) {
        return get().contains(option);
    }

    public void toggle(String option) {
        Set<String> current = new HashSet<>(get());
        if (current.contains(option)) {
            current.remove(option);
        } else {
            current.add(option);
        }
        set(Collections.unmodifiableSet(current));
    }
}
