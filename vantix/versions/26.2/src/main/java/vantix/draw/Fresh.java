package vantix.draw;

import net.minecraft.client.renderer.entity.state.EntityRenderState;

/** Takes out of a used {@link States state} what is only written for some mobs. */
final class Fresh {
    private Fresh() {}

    static void clean(EntityRenderState state) {
        state.distanceToCameraSq = 0;
        state.nameTag = null;
        state.nameTagAttachment = null;
        state.scoreText = null;
    }
}
