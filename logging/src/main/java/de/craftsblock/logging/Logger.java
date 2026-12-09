package de.craftsblock.logging;

import de.craftsblock.logging.mutate.LogLineMutator;

import java.util.function.Consumer;

public interface Logger<T extends Logger<T>> extends AutoCloseable {

    LoggerBuilder<T> toBuilder();

    void info(String text);

    void info(String format, Object... args);

    void warning(String text);

    void warning(String format, Object... args);

    void error(String text);

    void error(String format, Object... args);

    void error(Throwable throwable);

    void error(String message, Throwable throwable);

    void debug(String text);

    void debug(String format, Object... args);

    T cloneWithName(String name);

    boolean isDebug();

    void setDebug(boolean debug);

    void atomic(Consumer<T> action);

    void consoleOnly(Consumer<T> action);

    void registerMutator(LogLineMutator mutator);

    void unregisterMutator(LogLineMutator mutator);

    void flush();

    @Override
    void close();

    default String format(String format, Object... args) {
        return String.format(format, args);
    }

}
