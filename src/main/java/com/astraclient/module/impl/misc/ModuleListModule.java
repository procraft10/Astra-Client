package com.astraclient.module.impl.misc;

import com.astraclient.AstraClient;
import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.theme.ThemeManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.Comparator;

public final class ModuleListModule extends Module {
    private static ModuleListModule instance;

    public ModuleListModule() {
        super("ModuleList", "Shows enabled modules on screen.", Category.MISC);
        instance = this;
        setEnabled(true);
        hudX(8);
        hudY(22);
    }

    public static void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.options.hudHidden || client.player == null) return;
        ModuleListModule self = instance;
        if (self == null || !self.enabled()) return;

        int textColor = ThemeManager.accent();

        double scale = self.hudScale();
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(self.hudX(), self.hudY());
        matrices.scale((float) scale, (float) scale);

        int y = 0;
        for (Module module : AstraClient.MODULES.all().stream()
                 .filter(Module::enabled)
                 .filter(m -> !m.isHiddenFromList())
                 .sorted(Comparator.comparing(Module::name))
                 .toList()) {
            context.drawTextWithShadow(client.textRenderer, module.name(), 0, y, textColor);
            y += 11;
        }
        matrices.popMatrix();
    }
}
