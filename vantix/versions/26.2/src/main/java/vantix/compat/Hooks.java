package vantix.compat;

/** Fabric's events whose names differ between Minecraft versions. */
public final class Hooks {
    private Hooks() {}

    /** Runs after the world is drawn and before menus. */
    public static void afterWorld(Runnable r) {
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.END_MAIN.register(context -> r.run());
    }

    /** Lets blocks change with what's next to them, where a resource pack says how. */
    public static void joined() {
        net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin.register(
                (shared, thread) -> java.util.concurrent.CompletableFuture.supplyAsync(() -> vantix.ctm.Rules.of(shared.resourceManager()), thread),
                (rules, models) -> {
                    models.modifyBlockModelAfterBake().register((model, context) -> {
                        var look = vantix.ctm.Look.of(rules, context.state());
                        return look == null ? model : new JoinedModel(model, look);
                    });
                });
    }

    /** Draws on the HUD, over the rest of it. */
    public static void hud(java.util.function.Consumer<Gfx> draw) {
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(Mc.id("corner"), (g, time) -> draw.accept(new Gfx(g)));
    }

    /** Whether a structure's blocks can be worked out without those around them. */
    public static boolean oneByOne(net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor p, net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings how) {
        return !p.evaluatesEntirePieceState();
    }
}
