package vantix.draw;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.client.renderer.entity.state.SlimeRenderState;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.world.entity.Entity;

import java.util.Set;
import java.util.function.Supplier;

/**
 * Before a mob is drawn, all about it is noted in an object that's made anew for each mob and picture. The same one can
 * be used again for the kinds whose renderer writes all of it each time, so there's less to clean up after.
 */
public final class States {
    private States() {}

    /** An entity, which keeps its own. */
    public interface Owner {
        Kept vantix$kept();

        void vantix$kept(Kept kept);
    }

    /** What an entity keeps, for which renderer, and the round it was last used in. */
    public static final class Kept {
        private final EntityRenderState state;
        private final EntityRenderer<?, ?> renderer;
        private int round;

        private Kept(EntityRenderState state, EntityRenderer<?, ?> renderer) {
            this.state = state;
            this.renderer = renderer;
        }
    }

    /** Exactly these. Another mod's own kind of one may have something in it that isn't written each time. */
    private static final Set<Class<?>> WHOLE = Set.of(SlimeRenderState.class, SheepRenderState.class, VillagerRenderState.class, ItemEntityRenderState.class, ArmorStandRenderState.class);
    private static boolean on;
    private static int round;

    /** The mobs for a picture are looked at, or that's done. Shadows are a round of their own. */
    public static void round(boolean starts) {
        if (!RenderSystem.isOnRenderThread()) return;
        on = starts;
        if (starts) round++;
    }

    public static EntityRenderState get(EntityRenderer<?, ?> renderer, Entity entity, Supplier<EntityRenderState> make) {
        if (!on || !RenderSystem.isOnRenderThread()) return make.get();
        Owner owner = (Owner) entity;
        Kept kept = owner.vantix$kept();
        // the same mob may be asked for twice in a round, and the first one is still needed then
        if (kept != null && kept.renderer == renderer && kept.round != round) {
            kept.round = round;
            Fresh.clean(kept.state);
            ((FabricRenderState) kept.state).clearExtraData();
            return kept.state;
        }
        EntityRenderState state = make.get();
        if (WHOLE.contains(state.getClass())) {
            kept = new Kept(state, renderer);
            kept.round = round;
            owner.vantix$kept(kept);
        }
        return state;
    }
}
