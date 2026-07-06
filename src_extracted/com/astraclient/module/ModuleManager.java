package com.astraclient.module;

import com.astraclient.module.impl.combat.KillAuraModule;
import com.astraclient.module.impl.misc.PacketMineModule;
import com.astraclient.module.impl.movement.HClipModule;
import com.astraclient.module.impl.movement.PearlClipModule;
import com.astraclient.module.impl.movement.SpeedModule;
import com.astraclient.module.impl.movement.VClipModule;
import com.astraclient.module.impl.player.FastMineModule;
import com.astraclient.module.impl.player.InventoryCleanerModule;
import com.astraclient.module.impl.visual.FullbrightModule;
import com.astraclient.module.impl.world.NukerModule;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.class_310;

public final class ModuleManager {
    private final List<Module> modules = new ArrayList<>();

    public void bootstrap() {
        register(new KillAuraModule());
        register(new NukerModule());
        register(new SpeedModule());
        register(new VClipModule());
        register(new HClipModule());
        register(new PearlClipModule());
        register(new PacketMineModule());
        register(new InventoryCleanerModule());
        register(new FastMineModule());
        register(new FullbrightModule());
        register(new PlaceholderModule("AimBot", "Smooth and snap aim settings scaffold.", Category.COMBAT));
        register(new PlaceholderModule("Reach", "Combat/block reach settings scaffold.", Category.COMBAT));
        register(new PlaceholderModule("AutoCriticals", "Critical hit timing settings scaffold.", Category.COMBAT));
        register(new PlaceholderModule("Velocity", "Knockback strength settings scaffold.", Category.COMBAT));
        register(new PlaceholderModule("AutoShield", "Shield timing settings scaffold.", Category.COMBAT));
        register(new PlaceholderModule("AutoBlock", "Block interaction timing settings scaffold.", Category.COMBAT));
        register(new PlaceholderModule("Blink", "Packet buffering settings scaffold.", Category.MOVEMENT));
        register(new PlaceholderModule("Fly", "Multiple flight mode settings scaffold.", Category.MOVEMENT));
        register(new PlaceholderModule("LongJump", "Height and distance settings scaffold.", Category.MOVEMENT));
        register(new PlaceholderModule("NoFall", "Fall handling settings scaffold.", Category.MOVEMENT));
        register(new PlaceholderModule("Jesus", "Liquid walking settings scaffold.", Category.MOVEMENT));
        register(new PlaceholderModule("Timer", "Tick speed settings scaffold.", Category.MOVEMENT));
        register(new PlaceholderModule("AutoArmor", "Armor delay and priority settings scaffold.", Category.PLAYER));
        register(new PlaceholderModule("AutoTotem", "Totem threshold settings scaffold.", Category.PLAYER));
        register(new PlaceholderModule("FastPlace", "Placement delay settings scaffold.", Category.PLAYER));
        register(new PlaceholderModule("FastUse", "Use action timing settings scaffold.", Category.PLAYER));
        register(new PlaceholderModule("NoRotate", "Server rotation override settings scaffold.", Category.PLAYER));
        register(new PlaceholderModule("AutoRefill", "Hotbar refill settings scaffold.", Category.PLAYER));
        register(new PlaceholderModule("ESP", "Entity outline/color settings scaffold.", Category.VISUAL));
        register(new PlaceholderModule("Tracers", "Line thickness/color settings scaffold.", Category.VISUAL));
        register(new PlaceholderModule("Nametags", "Health and item display settings scaffold.", Category.VISUAL));
        register(new PlaceholderModule("StorageESP", "Container highlight settings scaffold.", Category.VISUAL));
        register(new PlaceholderModule("Crosshair", "Dynamic crosshair settings scaffold.", Category.VISUAL));
        register(new PlaceholderModule("DamageIndicators", "Floating damage text settings scaffold.", Category.VISUAL));
        register(new PlaceholderModule("Scaffold", "Placement and rotation settings scaffold.", Category.MISC));
        register(new PlaceholderModule("AntiBot", "Bot filter settings scaffold.", Category.MISC));
        register(new PlaceholderModule("AntiAFK", "AFK movement pattern settings scaffold.", Category.MISC));
        register(new PlaceholderModule("AutoTool", "Tool selection settings scaffold.", Category.MISC));
        register(new PlaceholderModule("NoSlow", "Item/web slowdown settings scaffold.", Category.MISC));
        register(new PlaceholderModule("XRay", "Block list editor scaffold.", Category.WORLD));
        register(new PlaceholderModule("LightOverlay", "Light level overlay scaffold.", Category.WORLD));
        register(new PlaceholderModule("EntityHighlighter", "Entity highlighter scaffold.", Category.WORLD));
        register(new PlaceholderModule("PhaseAssist", "Advanced movement experiment scaffold.", Category.EXPLOITS));
        register(new PlaceholderModule("DisablerLab", "Private test-server exploit research scaffold.", Category.EXPLOITS));
    }

    public void tick(class_310 client) {
        for (Module module : modules) {
            if (module.enabled()) {
                module.tick(client);
            }
        }
    }

    public void register(Module module) {
        modules.add(module);
        modules.sort(Comparator.comparing(Module::name));
    }

    public List<Module> all() {
        return List.copyOf(modules);
    }

    public List<Module> enabled() {
        return modules.stream().filter(Module::enabled).toList();
    }

    public List<Module> byCategory(Category category) {
        return modules.stream().filter(module -> module.category() == category).toList();
    }

    public Optional<Module> find(String name) {
        String normalized = name.toLowerCase(Locale.ROOT);
        return modules.stream().filter(module -> module.name().toLowerCase(Locale.ROOT).equals(normalized)).findFirst();
    }
}
