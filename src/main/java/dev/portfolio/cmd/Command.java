package dev.portfolio.cmd;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method as a command handler. The method must have the signature
 * {@code (CommandSender sender, String[] args)}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Command {
    String name();

    String permission() default "";

    /** Cooldown in seconds; zero disables it. */
    int cooldown() default 0;

    String usage() default "";

    String description() default "";
}
