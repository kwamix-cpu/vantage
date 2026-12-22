package vantix.mixin;

import net.minecraft.client.renderer.chunk.SectionCompiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.draw.Moving;
import vantix.terrain.Region;
import vantix.terrain.Shelf;

@Mixin(SectionCompiler.Results.class)
public abstract class ResultsMixin implements Region.Kept {
    @Unique private int[][] vantix$groups;
    @Unique private Moving[] vantix$moving;

    @Override public int[][] vantix$groups() { return vantix$groups; }

    @Override public void vantix$groups(int[][] groups) { vantix$groups = groups; }

    @Override public Moving[] vantix$moving() { return vantix$moving; }

    @Override public void vantix$moving(Moving[] moving) { vantix$moving = moving; }

    @Override public Shelf.Place[] vantix$corners() { return null; }

    @Override public Shelf.Place[] vantix$orders() { return null; }
}
