package com.astraclient.module.setting;

public final class ModeSetting extends Setting<String> {
    private final String[] options;
    private int index;

    public ModeSetting(String name, String defaultValue, String[] options) {
        super(name, defaultValue);
        this.options = options;
        this.index = findIndex(defaultValue);
    }

    public ModeSetting(String name, String defaultValue, String[] options, String description) {
        super(name, defaultValue, description);
        this.options = options;
        this.index = findIndex(defaultValue);
    }

    @Override
    public void set(String value) {
        int idx = findIndex(value);
        if (idx >= 0) {
            index = idx;
            super.set(value);
        }
    }

    public String[] options() { return options; }
    public int index() { return index; }
    public boolean is(String value) { return value.equals(get()); }

    public void next() {
        index = (index + 1) % options.length;
        super.set(options[index]);
    }

    public void select(int idx) {
        if (idx >= 0 && idx < options.length) {
            index = idx;
            super.set(options[idx]);
        }
    }

    private int findIndex(String value) {
        for (int i = 0; i < options.length; i++) {
            if (options[i].equals(value)) return i;
        }
        return 0;
    }
}
