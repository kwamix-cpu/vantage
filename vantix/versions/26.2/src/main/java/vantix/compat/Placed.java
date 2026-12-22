package vantix.compat;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.ScreenArea;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * What a layer of a menu holds, with where each thing is written down next to each other. Before anything is put in a
 * menu the game looks through all of it for what lies under it, and this makes that look short.
 */
public final class Placed<T> extends ArrayList<T> {
    private int[] edges = new int[64];
    private int count, seen;
    private int left = Integer.MAX_VALUE, top = Integer.MAX_VALUE, right = Integer.MIN_VALUE, bottom = Integer.MIN_VALUE;

    @Override public boolean add(T what) {
        ScreenRectangle r = ((ScreenArea) what).bounds();
        seen++;
        if (r != null) {
            if (count + 4 > edges.length) edges = Arrays.copyOf(edges, edges.length * 2);
            edges[count++] = r.left();
            edges[count++] = r.top();
            edges[count++] = r.right();
            edges[count++] = r.bottom();
            left = Math.min(left, r.left());
            top = Math.min(top, r.top());
            right = Math.max(right, r.right());
            bottom = Math.max(bottom, r.bottom());
        }
        return super.add(what);
    }

    /** Whether the places are still those of what's in here: a mod may have taken something out. */
    public boolean known() { return seen == size(); }

    public boolean under(ScreenRectangle r) {
        int l = r.left(), t = r.top(), e = r.right(), b = r.bottom();
        if (left >= e || right <= l || top >= b || bottom <= t) return false;
        // what was put in last is the likeliest to be there
        for (int i = count - 4; i >= 0; i -= 4) if (edges[i] < e && edges[i + 2] > l && edges[i + 1] < b && edges[i + 3] > t) return true;
        return false;
    }
}
