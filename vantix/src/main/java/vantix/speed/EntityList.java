package vantix.speed;

import java.util.List;

/** The list an entity section keeps, without a wrapper around it. */
public interface EntityList<T> {
    List<T> vantix$list();

    /** Those of one class. */
    List<T> vantix$list(Class<?> of);
}
