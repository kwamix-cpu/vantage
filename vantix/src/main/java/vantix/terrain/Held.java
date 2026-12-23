package vantix.terrain;

import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;

import java.util.Arrays;
import java.util.List;

/** What there was to draw last time, to tell whether it's still the same. */
final class Held {
    private RenderSection[] sections = new RenderSection[0];
    private SectionMesh[] meshes = new SectionMesh[0];
    /** The meshes that are ours and have something in them, null for the others. */
    private Region.Kept[] ours = new Region.Kept[0];
    private int count;

    boolean same(List<RenderSection> now) {
        if (now.size() != count) return false;
        for (int i = 0; i < count; i++) {
            RenderSection section = now.get(i);
            if (section != sections[i] || section.getSectionMesh() != meshes[i]) return false;
        }
        return true;
    }

    /** The meshes are the ones to use then: one that comes in meanwhile is noticed next time. */
    void keep(List<RenderSection> now) {
        int n = now.size();
        if (n > sections.length) {
            sections = Arrays.copyOf(sections, n * 2);
            meshes = Arrays.copyOf(meshes, n * 2);
            ours = Arrays.copyOf(ours, n * 2);
        }
        for (int i = 0; i < n; i++) {
            sections[i] = now.get(i);
            SectionMesh mesh = sections[i].getSectionMesh();
            if (mesh == meshes[i]) continue;
            meshes[i] = mesh;
            ours[i] = mesh instanceof Region.Kept kept && mesh.hasRenderableLayers() ? kept : null;
        }
        if (n < count) {
            Arrays.fill(sections, n, count, null);
            Arrays.fill(meshes, n, count, null);
            Arrays.fill(ours, n, count, null);
        }
        count = n;
    }

    SectionMesh mesh(int i) { return meshes[i]; }

    Region.Kept ours(int i) { return ours[i]; }
}
