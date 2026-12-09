
package de.craftsblock.logging;

import de.craftsblock.logging.adapter.ConsoleLogAdapter;
import de.craftsblock.logging.adapter.FileLogAdapter;
import de.craftsblock.logging.adapter.LogAdapter;
import de.craftsblock.logging.mutate.LogLineMutator;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

public final class LoggerBuilder<T extends Logger> {

    private final Function<LoggerBuilder<T>, T> factory;

    private final List<LogAdapter> adapters = new CopyOnWriteArrayList<>();
    private final List<LogLineMutator> mutators = new CopyOnWriteArrayList<>();

    private String name;
    private boolean debug;
    private boolean plain;

    public LoggerBuilder(Function<LoggerBuilder<T>, T> factory) {
        this(factory, true);
    }

    public LoggerBuilder(
            Function<LoggerBuilder<T>, T> factory,
            boolean defaults
    ) {
        this.factory = Objects.requireNonNull(factory, "factory");

        if (defaults) {
            adapters.add(new ConsoleLogAdapter());

            try {
                adapters.add(new FileLogAdapter(Path.of("logs"), 10));
            } catch (IOException e) {
                throw new IllegalStateException(
                        "Could not initialize default file logging", e
                );
            }
        }
    }

    public LoggerBuilder<T> logAdapter(LogAdapter adapter) {
        adapters.add(Objects.requireNonNull(adapter, "adapter"));
        return this;
    }

    public LoggerBuilder<T> clearLogAdapters() {
        adapters.clear();
        return this;
    }

    public LoggerBuilder<T> mutator(LogLineMutator mutator) {
        mutators.add(Objects.requireNonNull(mutator, "mutator"));
        return this;
    }

    public LoggerBuilder<T> clearMutators() {
        mutators.clear();
        return this;
    }

    public LoggerBuilder<T> name(String name) {
        this.name = name;
        return this;
    }

    public LoggerBuilder<T> debug(boolean debug) {
        this.debug = debug;
        return this;
    }

    public LoggerBuilder<T> plain(boolean plain) {
        this.plain = plain;
        return this;
    }

    public List<LogAdapter> adapters() {
        return List.copyOf(adapters);
    }

    public List<LogLineMutator> mutators() {
        return List.copyOf(mutators);
    }

    public String name() {
        return name;
    }

    public boolean debug() {
        return debug;
    }

    public boolean plain() {
        return plain;
    }

    public T build() {
        return factory.apply(this);
    }

}
