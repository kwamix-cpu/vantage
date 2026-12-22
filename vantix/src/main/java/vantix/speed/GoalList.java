package vantix.speed;

import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import net.minecraft.world.entity.ai.goal.WrappedGoal;

/** A mob's goals, which can also be walked through as a plain list. The list is made again when someone could have changed them. */
public final class GoalList extends ObjectLinkedOpenHashSet<WrappedGoal> {
    private transient WrappedGoal[] list;

    public WrappedGoal[] list() {
        WrappedGoal[] l = list;
        if (l == null) {
            l = new WrappedGoal[size()];
            int i = 0;
            for (ObjectListIterator<WrappedGoal> it = super.iterator(); it.hasNext(); ) l[i++] = it.next();
            list = l;
        }
        return l;
    }

    /** Where to go on after the goal that was at i, when the goals changed under way. */
    public static int after(WrappedGoal[] now, WrappedGoal done, int i) {
        for (int k = 0; k < now.length; k++) {
            if (now[k] == done) return k + 1;
        }
        return Math.min(i, now.length);
    }

    @Override
    public boolean add(WrappedGoal g) {
        list = null;
        return super.add(g);
    }

    @Override
    public boolean remove(Object g) {
        list = null;
        return super.remove(g);
    }

    @Override
    public void clear() {
        list = null;
        super.clear();
    }

    @Override
    public WrappedGoal removeFirst() {
        list = null;
        return super.removeFirst();
    }

    @Override
    public WrappedGoal removeLast() {
        list = null;
        return super.removeLast();
    }

    // whoever walks through the set may also take goals out
    @Override
    public ObjectListIterator<WrappedGoal> iterator() {
        list = null;
        return super.iterator();
    }

    @Override
    public ObjectListIterator<WrappedGoal> iterator(WrappedGoal from) {
        list = null;
        return super.iterator(from);
    }
}
