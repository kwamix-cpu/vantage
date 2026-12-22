package vantix.speed.mixin.move;

import net.minecraft.util.ClassInstanceMultiMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.EntityList;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Mixin(ClassInstanceMultiMap.class)
abstract class InstanceMapMixin<T> implements EntityList<T> {
    @Shadow @Final private List<T> allInstances;
    @Shadow @Final private Map<Class<?>, List<T>> byClass;
    @Shadow @Final private Class<T> baseClass;

    @Shadow public abstract <S> Collection<S> find(Class<S> type);

    @Override public List<T> vantix$list() { return allInstances; }

    @Override
    public List<T> vantix$list(Class<?> of) {
        if (of == baseClass) return allInstances;
        List<T> l = byClass.get(of);
        if (l == null) {
            find(of);
            l = byClass.get(of);
        }
        return l;
    }
}
