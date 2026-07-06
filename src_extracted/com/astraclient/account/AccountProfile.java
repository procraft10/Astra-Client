package com.astraclient.account;

import java.util.UUID;

public record AccountProfile(String label, String provider, UUID id) {
    public static AccountProfile offline(String label) {
        return new AccountProfile(label, "Local", UUID.nameUUIDFromBytes(label.getBytes()));
    }
}
