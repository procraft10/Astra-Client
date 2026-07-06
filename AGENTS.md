## Build

```powershell
$env:JAVA_HOME = "$env:USERPROFILE\.jdks\ms-21.0.11"
.\gradlew.bat build
```

## Key Context

- `SilentInventoryScreen` initializes Fabric's screen events via `instance.init(client, width, height)` in its `initFabricEvents()` method. This calls Fabric's mixin-injected `Screen.init()` which sets `fabric_eventsInitialized = true` — no `client.setScreen()` save/restore needed, avoiding blur effects and screen close side effects.
- `ContainerAuraModule` uses `ScreenEvents.AFTER_INIT` to replace chest screens immediately (same frame, before any render) via a `pendingScreenHide` flag set right before `interactBlock`. This eliminates the one-tick blink where the chest screen was visible.
- `ContainerAuraModule.tick()` still has a fallback replacement for chest screens that were already open before the module was enabled. The fallback condition checks `chestOpen` (handler != player screen handler) so login splash screens, chat screens, etc. are never replaced.
