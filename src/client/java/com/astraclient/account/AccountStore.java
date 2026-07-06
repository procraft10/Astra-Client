package com.astraclient.account;

import java.util.ArrayList;
import java.util.List;

public final class AccountStore {
    private static final AccountStore INSTANCE = new AccountStore();
    private final List<AccountProfile> profiles = new ArrayList<>();
    private AccountProfile selected = AccountProfile.offline("Default");

    private AccountStore() {
        profiles.add(selected);
    }

    public static AccountStore get() {
        return INSTANCE;
    }

    public List<AccountProfile> profiles() {
        return List.copyOf(profiles);
    }

    public AccountProfile selected() {
        return selected;
    }

    public void add(String label) {
        AccountProfile profile = AccountProfile.offline(label.isBlank() ? "Astra User" : label);
        profiles.add(profile);
        selected = profile;
    }

    public void remove(AccountProfile profile) {
        profiles.remove(profile);
        if (profiles.isEmpty()) {
            profiles.add(AccountProfile.offline("Default"));
        }
        selected = profiles.get(0);
    }

    public void select(AccountProfile profile) {
        if (profiles.contains(profile)) {
            selected = profile;
        }
    }
}
