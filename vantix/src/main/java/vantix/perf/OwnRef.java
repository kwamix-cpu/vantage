package vantix.perf;

import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;

/** On every mob: a loose hold on itself, which TRansition would otherwise make anew for each one in each frame. */
public interface OwnRef {
    WeakReference<Object> vantix$ref();

    static WeakReference<?> of(@Nullable Object entity) { return entity instanceof OwnRef own ? own.vantix$ref() : new WeakReference<>(entity); }
}
