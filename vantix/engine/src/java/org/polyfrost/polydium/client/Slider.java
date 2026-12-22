package org.polyfrost.polydium.client;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** A number setting, with the words Vantage's menu shows for it. */
@Retention(RetentionPolicy.RUNTIME)
public @interface Slider {
    String title();

    String description() default "";

    float min();

    float max();

    float step();
}
