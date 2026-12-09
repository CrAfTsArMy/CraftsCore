package de.craftsblock.logging.impl;

import de.craftsblock.logging.LogLevel;
import de.craftsblock.logging.Logger;
import de.craftsblock.logging.LoggerBuilder;
import de.craftsblock.logging.adapter.ConsoleLogAdapter;
import de.craftsblock.logging.adapter.LogAdapter;
import de.craftsblock.logging.internal.LogEvent;
import de.craftsblock.logging.internal.LogEventProcessor;
import de.craftsblock.logging.internal.LogFormatter;
import de.craftsblock.logging.mutate.LogLineMutator;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class SyncLogger implements Logger<SyncLogger> {

    private final String name;

    private final List<LogAdapter> adapters;
    private final List<LogLineMutator> mutators;
    private final LogFormatter logFormatter;
    private final LogEventProcessor logEventProcessor;

    private volatile boolean debug;
    private volatile boolean closed;

    private SyncLogger(LoggerBuilder<SyncLogger> builder) {
        this(
                builder.adapters(),
                builder.mutators(),
                builder.plain() ? LogFormatter.plain() : LogFormatter.ascii(),
                builder.name(),
                builder.debug()
        );
    }

    private SyncLogger(
            List<LogAdapter> adapters,
            List<LogLineMutator> mutators,
            LogFormatter logFormatter,
            String name,
            boolean debug
    ) {
        this.adapters = List.copyOf(adapters);
        this.mutators = new CopyOnWriteArrayList<>(mutators);
        this.logFormatter = logFormatter;
        this.logEventProcessor = new LogEventProcessor(mutators, logFormatter);

        this.name = name;
        this.debug = debug;
    }

    public static LoggerBuilder<SyncLogger> newBuilder() {
        return new LoggerBuilder<>(SyncLogger::new);
    }

    public static SyncLogger newInstance() {
        return newBuilder().build();
    }

    public static SyncLogger newInstance(
            Consumer<LoggerBuilder<SyncLogger>> configurator
    ) {
        Objects.requireNonNull(configurator, "configurator");

        LoggerBuilder<SyncLogger> builder = newBuilder();
        configurator.accept(builder);

        return builder.build();
    }

    @Override
    public LoggerBuilder<SyncLogger> toBuilder() {
        LoggerBuilder<SyncLogger> builder = new LoggerBuilder<SyncLogger>(
                SyncLogger::new,
                false
        ).debug(debug)
                .name(name);

        adapters.forEach(builder::logAdapter);
        mutators.forEach(builder::mutator);

        return builder;
    }

    private void log(LogLevel level, String template, Object... arguments) {
        if (closed || (level == LogLevel.DEBUG && !debug)) {
            return;
        }

        String threadName = Thread.currentThread().getName();
        String effectiveName = name != null ? name : threadName;

        try {
            this.logEventProcessor.process(new LogEvent(
                    OffsetDateTime.now(),
                    level,
                    effectiveName,
                    threadName,
                    template,
                    arguments == null ? new Object[0] : arguments,
                    adapters
            ));
        } catch (Exception failure) {
            failure.printStackTrace(System.err);
        }
    }

    @Override
    public void info(String text) {
        log(LogLevel.INFO, text);
    }

    @Override
    public void info(String format, Object... args) {
        log(LogLevel.INFO, format, args);
    }

    @Override
    public void warning(String text) {
        log(LogLevel.WARNING, text);
    }

    @Override
    public void warning(String format, Object... args) {
        log(LogLevel.WARNING, format, args);
    }

    @Override
    public void error(String text) {
        log(LogLevel.ERROR, text);
    }

    @Override
    public void error(String format, Object... args) {
        log(LogLevel.ERROR, format, args);
    }

    @Override
    public void error(Throwable throwable) {
        Objects.requireNonNull(throwable, "throwable");

        StringWriter writer = new StringWriter();
        throwable.printStackTrace(new PrintWriter(writer));

        for (String line : writer.toString().split("\\R")) {
            log(LogLevel.EXCEPTION, line);
        }
    }

    @Override
    public void error(String message, Throwable throwable) {
        if (message != null) {
            log(LogLevel.EXCEPTION, message);
        }

        error(throwable);
    }

    @Override
    public void debug(String text) {
        log(LogLevel.DEBUG, text);
    }

    @Override
    public void debug(String format, Object... args) {
        log(LogLevel.DEBUG, format, args);
    }

    @Override
    public SyncLogger cloneWithName(String name) {
        return new SyncLogger(adapters, mutators, logFormatter, name, debug);
    }

    @Override
    public boolean isDebug() {
        return debug;
    }

    @Override
    public void setDebug(boolean debug) {
        this.debug = debug;
    }

    @Override
    public void atomic(Consumer<SyncLogger> action) {
        Objects.requireNonNull(action, "action").accept(this);
    }

    @Override
    public void consoleOnly(Consumer<SyncLogger> action) {
        Objects.requireNonNull(action, "action");

        List<LogAdapter> consoleAdapters = adapters.stream()
                .filter(ConsoleLogAdapter.class::isInstance)
                .toList();

        SyncLogger scoped = new SyncLogger(
                consoleAdapters,
                mutators,
                logFormatter,
                name,
                debug
        );

        action.accept(scoped);
    }

    @Override
    public void registerMutator(LogLineMutator mutator) {
        mutators.add(Objects.requireNonNull(mutator, "mutator"));
    }

    @Override
    public void unregisterMutator(LogLineMutator mutator) {
        mutators.remove(mutator);
    }

    @Override
    public void flush() {
        for (LogAdapter adapter : adapters) {
            try {
                adapter.flush();
            } catch (Exception failure) {
                failure.printStackTrace(System.err);
            }
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }

        closed = true;

        for (LogAdapter adapter : adapters) {
            try {
                adapter.close();
            } catch (Exception failure) {
                failure.printStackTrace(System.err);
            }
        }
    }

}