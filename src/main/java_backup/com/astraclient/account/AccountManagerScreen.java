package com.astraclient.account;

import net.minecraft.class_10799;
import net.minecraft.class_2561;
import net.minecraft.class_2960;
import net.minecraft.class_332;
import net.minecraft.class_342;
import net.minecraft.class_4185;
import net.minecraft.class_437;

public final class AccountManagerScreen extends class_437 {
    private static final class_2960 ASTRA_LOGO = class_2960.method_60655("astra-client", "textures/gui/logo.png");
    private final class_437 parent;
    private class_342 labelBox;

    public AccountManagerScreen(class_437 parent) {
        super(class_2561.method_43470("Astra Accounts"));
        this.parent = parent;
    }

    @Override
    protected void method_25426() {
        labelBox = new class_342(field_22793, field_22789 / 2 - 110, 58, 220, 20, class_2561.method_43470("Account label"));
        labelBox.method_47404(class_2561.method_43470("Microsoft/Mojang label"));
        method_37063(labelBox);
        method_37063(class_4185.method_46430(class_2561.method_43470("Add Local Profile"), button -> AccountStore.get().add(labelBox.method_1882()))
                .method_46434(field_22789 / 2 - 110, 84, 220, 20).method_46431());
        method_37063(class_4185.method_46430(class_2561.method_43470("Done"), button -> method_25419())
                .method_46434(field_22789 / 2 - 110, field_22790 - 36, 220, 20).method_46431());
    }

    @Override
    public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
        super.method_25394(context, mouseX, mouseY, delta);
        context.method_25290(class_10799.field_56883, ASTRA_LOGO, field_22789 / 2 - 90, 12, 0.0f, 0.0f, 180, 98, 180, 98);
        context.method_25300(field_22793, "Selected: " + AccountStore.get().selected().label(), field_22789 / 2, 40, 0xFFFFFFFF);
        int y = 122;
        for (AccountProfile profile : AccountStore.get().profiles()) {
            int color = profile.equals(AccountStore.get().selected()) ? 0xFF84C9EE : 0xFFFFFFFF;
            context.method_25303(field_22793, profile.label() + " (" + profile.provider() + ")", field_22789 / 2 - 110, y, color);
            y += 14;
        }
        context.method_25300(field_22793, "OAuth/device login integration belongs here; no passwords are stored by this scaffold.", field_22789 / 2, field_22790 - 54, 0xFF6F8098);
    }

    @Override
    public void method_25419() {
        if (field_22787 != null) {
            field_22787.method_1507(parent);
        }
    }
}
