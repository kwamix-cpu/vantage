package org.polyfrost.polydium.client;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** An on/off setting, with the words Vantage's menu shows for it. */
@Retention(RetentionPolicy.RUNTIME)
public @interface Switch {
    String title();

    String description() default "";
}
