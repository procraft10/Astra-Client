package com.astraclient.module;

import com.astraclient.module.impl.combat.AttributeSwapModule;
import com.astraclient.module.impl.combat.AutoClickerModule;
import com.astraclient.module.impl.combat.CancelInteractModule;
import com.astraclient.module.impl.combat.KillAuraModule;
import com.astraclient.module.impl.combat.MaceDamageModule;
import com.astraclient.module.impl.combat.NoScreenShakeModule;
import com.astraclient.module.impl.combat.ReachModule;
import com.astraclient.module.impl.combat.VelocityModule;
import com.astraclient.module.impl.misc.AutoBanLoggerModule;
import com.astraclient.module.impl.misc.ConversationModule;
import com.astraclient.module.impl.misc.ModuleListModule;
import com.astraclient.module.impl.misc.PacketMineModule;
import com.astraclient.module.impl.misc.AntiSlangModule;
import com.astraclient.module.impl.misc.AutoCensorModule;
import com.astraclient.module.impl.misc.AutoChatGamesModule;
import com.astraclient.module.impl.misc.ClientSpooferModule;
import com.astraclient.module.impl.misc.RadioModule;
import com.astraclient.module.impl.movement.AutoSprintModule;
import com.astraclient.module.impl.movement.AutoWalkModule;
import com.astraclient.module.impl.movement.BlinkModule;
import com.astraclient.module.impl.movement.FollowModule;
import com.astraclient.module.impl.movement.FreecamModule;
import com.astraclient.module.impl.movement.FreelookModule;
import com.astraclient.module.impl.movement.GuiMoveModule;
import com.astraclient.module.impl.movement.HClipModule;
import com.astraclient.module.impl.movement.PearlClipModule;
import com.astraclient.module.impl.movement.SpeedModule;
import com.astraclient.module.impl.movement.VClipModule;
import com.astraclient.module.impl.player.AntiMacroCheckModule;
import com.astraclient.module.impl.player.AutoArmorModule;
import com.astraclient.module.impl.player.AutoMineModule;
import com.astraclient.module.impl.player.AutoRespawnModule;
import com.astraclient.module.impl.player.AutoToolModule;
import com.astraclient.module.impl.player.ChestLooterModule;
import com.astraclient.module.impl.player.ContainerAuraModule;
import com.astraclient.module.impl.player.DeathAuraModule;
import com.astraclient.module.impl.player.EasyUseModule;
import com.astraclient.module.impl.player.FastMineModule;
import com.astraclient.module.impl.player.InventoryCleanerModule;
import com.astraclient.module.impl.player.InventorySortModule;
import com.astraclient.module.impl.player.OffhandModule;
import com.astraclient.module.impl.visual.FullbrightModule;
import com.astraclient.module.impl.visual.NametagsModule;
import com.astraclient.module.impl.visual.SkinBlinkModule;
import com.astraclient.module.impl.visual.CooldownsModule;
import com.astraclient.module.impl.visual.AntiFlameModule;
import com.astraclient.module.impl.visual.ESPModule;
import com.astraclient.module.impl.visual.SlugvdModule;
import com.astraclient.module.impl.visual.TargetHUDModule;
import com.astraclient.module.impl.visual.TracersModule;
import com.astraclient.module.impl.visual.ZoomModule;
import com.astraclient.module.impl.world.AutoBarrierModule;
import com.astraclient.module.impl.world.BrushModule;
import com.astraclient.module.impl.world.NukerModule;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class ModuleManager {
    private final List<Module> modules = new ArrayList<>();

    public void bootstrap() {
        // Combat
        register(new KillAuraModule());
        register(new AutoClickerModule());
        register(new ReachModule());
        register(new CancelInteractModule());
        register(new MaceDamageModule());
        register(new VelocityModule());
        register(new AttributeSwapModule());
        register(new NoScreenShakeModule());
        register(new PlaceholderModule("AutoCriticals", "Critical hit timing settings scaffold.", Category.COMBAT));
        register(new PlaceholderModule("AutoShield", "Shield timing settings scaffold.", Category.COMBAT));
        register(new PlaceholderModule("AutoBlock", "Block interaction timing settings scaffold.", Category.COMBAT));

        // Movement
        register(new AutoSprintModule());
        register(new SpeedModule());
        register(new VClipModule());
        register(new HClipModule());
        register(new PearlClipModule());
        register(new GuiMoveModule());
        register(new FreecamModule());
        register(new FreelookModule());
        register(new FollowModule());
        register(new BlinkModule());
        register(new AutoWalkModule());
        register(new PlaceholderModule("Fly", "Multiple flight mode settings scaffold.", Category.MOVEMENT));
        register(new PlaceholderModule("LongJump", "Height and distance settings scaffold.", Category.MOVEMENT));
        register(new PlaceholderModule("NoFall", "Fall handling settings scaffold.", Category.MOVEMENT));
        register(new PlaceholderModule("Jesus", "Liquid walking settings scaffold.", Category.MOVEMENT));
        register(new PlaceholderModule("Timer", "Tick speed settings scaffold.", Category.MOVEMENT));

        // Player
        register(new ContainerAuraModule());
        register(new ChestLooterModule());
        register(new EasyUseModule());
        register(new InventoryCleanerModule());
        register(new InventorySortModule());
        register(new FastMineModule());
        register(new AutoArmorModule());
        register(new AutoToolModule());
        register(new AutoMineModule());
        register(new AutoRespawnModule());
        register(new DeathAuraModule());
        register(new AntiMacroCheckModule());
        register(new OffhandModule());
        register(new PlaceholderModule("FastPlace", "Placement delay settings scaffold.", Category.PLAYER));
        register(new PlaceholderModule("FastUse", "Use action timing settings scaffold.", Category.PLAYER));
        register(new PlaceholderModule("NoRotate", "Server rotation override settings scaffold.", Category.PLAYER));
        register(new PlaceholderModule("AutoRefill", "Hotbar refill settings scaffold.", Category.PLAYER));

        // Visual
        register(new ESPModule());
        register(new TracersModule());
        register(new TargetHUDModule());
        register(new CooldownsModule());
        register(new NametagsModule());
        register(new FullbrightModule());
        register(new SkinBlinkModule());
        register(new SlugvdModule());
        register(new ZoomModule());
        register(new AntiFlameModule());
        register(new PlaceholderModule("StorageESP", "Container highlight settings scaffold.", Category.VISUAL));
        register(new PlaceholderModule("Crosshair", "Dynamic crosshair settings scaffold.", Category.VISUAL));
        register(new PlaceholderModule("DamageIndicators", "Floating damage text settings scaffold.", Category.VISUAL));

        // World
        register(new NukerModule());
        register(new BrushModule());
        register(new AutoBarrierModule());
        register(new PlaceholderModule("XRay", "Block list editor scaffold.", Category.WORLD));
        register(new PlaceholderModule("LightOverlay", "Light level overlay scaffold.", Category.WORLD));
        register(new PlaceholderModule("EntityHighlighter", "Entity highlighter scaffold.", Category.WORLD));

        // Misc
        register(new PacketMineModule());
        register(new RadioModule());
        register(new ModuleListModule());
        register(new ConversationModule());
        register(new ClientSpooferModule());
        register(new AutoBanLoggerModule());
        register(new AutoChatGamesModule());
        register(new AutoCensorModule());
        register(new AntiSlangModule());
        register(new PlaceholderModule("Scaffold", "Placement and rotation settings scaffold.", Category.MISC));
        register(new PlaceholderModule("AntiBot", "Bot filter settings scaffold.", Category.MISC));
        register(new PlaceholderModule("AntiAFK", "AFK movement pattern settings scaffold.", Category.MISC));
        register(new PlaceholderModule("NoSlow", "Item/web slowdown settings scaffold.", Category.MISC));

        // Exploits
        register(new PlaceholderModule("PhaseAssist", "Advanced movement experiment scaffold.", Category.EXPLOITS));
        register(new PlaceholderModule("DisablerLab", "Private test-server exploit research scaffold.", Category.EXPLOITS));
    }

    public void tick(MinecraftClient client) {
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
