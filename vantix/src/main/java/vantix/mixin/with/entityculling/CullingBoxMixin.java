package vantix.mixin.with.entityculling;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import vantix.perf.KnownBox;

/** Entity Culling measures every chest, sign and head anew, for each frame and each look around. Most of them never change their size. */
@Pseudo
@Mixin(targets = "dev.tr7zw.entityculling.EntityCullingMod", remap = false)
public abstract class CullingBoxMixin {
    /** Those that have a size of their own to tell are asked each time. */
    @Unique private static final ClassValue<Boolean> vantix$PLAIN = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> drawer) {
            try {
                return drawer.getMethod("getRenderBoundingBox", BlockEntity.class).getDeclaringClass().getName().startsWith("dev.tr7zw.entityculling.");
            } catch (NoSuchMethodException e) {
                return true;
            } catch (LinkageError e) {
                return false;
            }
        }
    };

    @WrapMethod(method = "setupAABB", require = 0, remap = false)
    private AABB vantix$known(BlockEntity of, BlockPos pos, Operation<AABB> measure) {
        AABB known = ((KnownBox) of).vantix$box();
        if (known != null) return known;
        AABB box = measure.call(of, pos);
        var drawer = of instanceof BannerBlockEntity ? null : Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(of);
        if (of instanceof BannerBlockEntity || drawer != null && vantix$PLAIN.get(drawer.getClass())) ((KnownBox) of).vantix$box(box);
        return box;
    }
}
