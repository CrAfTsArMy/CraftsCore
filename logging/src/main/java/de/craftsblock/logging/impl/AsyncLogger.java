package de.craftsblock.logging.impl;

import de.craftsblock.logging.LogLevel;
import de.craftsblock.logging.Logger;
import de.craftsblock.logging.LoggerBuilder;
import de.craftsblock.logging.adapter.ConsoleLogAdapter;
import de.craftsblock.logging.adapter.LogAdapter;
import de.craftsblock.logging.internal.AsyncLoggingWorker;
import de.craftsblock.logging.internal.LogBatch;
import de.craftsblock.logging.internal.LogEvent;
import de.craftsblock.logging.internal.LogFormatter;
import de.craftsblock.logging.mutate.LogLineMutator;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

public final class AsyncLogger implements Logger<AsyncLogger> {

    private static final Object[] EMPTY_ARGS = new Object[0];

    private final AsyncLoggingWorker worker;
    private final AtomicInteger activeHandles;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private final List<LogAdapter> adapters;
    private final List<LogLineMutator> mutators;
    private final LogFormatter logFormatter;

    private final String name;
    private final List<LogEvent> atomicEvents;
    private final List<LogAdapter> destination;

    private volatile boolean debug;

    private AsyncLogger(LoggerBuilder<AsyncLogger> builder) {
        this.debug = builder.debug();
        this.name = builder.name();

        this.adapters = List.copyOf(builder.adapters());
        this.mutators = new CopyOnWriteArrayList<>(builder.mutators());
        this.logFormatter = builder.plain() ? LogFormatter.plain() : LogFormatter.ascii();

        this.activeHandles = new AtomicInteger(1);
        this.atomicEvents = null;
        this.destination = this.adapters;

        this.worker = new AsyncLoggingWorker(adapters, mutators, logFormatter);
    }

    private AsyncLogger(
            AsyncLoggingWorker worker,
            AtomicInteger activeHandles,
            List<LogLineMutator> mutators,
            List<LogAdapter> adapters,
            LogFormatter logFormatter,
            boolean debug,
            String name,
            List<LogEvent> atomicEvents,
            List<LogAdapter> destination
    ) {
        this.worker = worker;
        this.mutators = mutators;
        this.activeHandles = activeHandles;
        this.adapters = adapters;
        this.logFormatter = logFormatter;
        this.debug = debug;
        this.name = name;
        this.atomicEvents = atomicEvents;
        this.destination = destination;
    }

    public static LoggerBuilder<AsyncLogger> newBuilder() {
        return new LoggerBuilder<>(AsyncLogger::new);
    }

    public static AsyncLogger newInstance() {
        return newBuilder().build();
    }

    public static AsyncLogger newInstance(
            Consumer<LoggerBuilder<AsyncLogger>> configurator
    ) {
        Objects.requireNonNull(configurator, "configurator");

        LoggerBuilder<AsyncLogger> builder = newBuilder();
        configurator.accept(builder);

        return builder.build();
    }

    @Override
    public LoggerBuilder<AsyncLogger> toBuilder() {
        LoggerBuilder<AsyncLogger> builder = new LoggerBuilder<AsyncLogger>(
                AsyncLogger::new,
                false
        ).debug(debug)
                .name(name);

        adapters.forEach(builder::logAdapter);
        mutators.forEach(builder::mutator);

        return builder;
    }

    private AsyncLogger scoped(List<LogEvent> collector, List<LogAdapter> destination) {
        return new AsyncLogger(
                worker,
                activeHandles,
                mutators,
                adapters,
                logFormatter,
                debug,
                name,
                collector,
                destination
        );
    }

    private void log(LogLevel level, String template, Object... args) {
        if (level == LogLevel.DEBUG && !debug) {
            return;
        }

        String threadName = Thread.currentThread().getName();
        String effectiveName = name != null ? name : threadName;
        Object[] safeArgs = (args == null || args.length == 0) ? EMPTY_ARGS : args.clone();

        LogEvent event = new LogEvent(
                OffsetDateTime.now(),
                level,
                effectiveName,
                threadName,
                template,
                safeArgs,
                destination
        );

        if (atomicEvents != null) {
            atomicEvents.add(event);
        } else {
            worker.submit(LogBatch.ofEvents(List.of(event)));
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
    public AsyncLogger cloneWithName(String name) {
        if (closed.get()) {
            throw new IllegalStateException("Cannot clone a closed logger");
        }

        activeHandles.incrementAndGet();
        return new AsyncLogger(
                worker,
                activeHandles,
                mutators,
                adapters,
                logFormatter,
                debug,
                name,
                atomicEvents,
                destination
        );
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
    public void atomic(Consumer<AsyncLogger> action) {
        Objects.requireNonNull(action, "action");
        if (atomicEvents != null) {
            action.accept(this);
            return;
        }

        List<LogEvent> events = new ArrayList<>();
        try {
            action.accept(scoped(events, destination));
        } finally {
            if (!events.isEmpty()) {
                worker.submit(LogBatch.ofEvents(events));
            }
        }
    }

    @Override
    public void consoleOnly(Consumer<AsyncLogger> action) {
        Objects.requireNonNull(action, "action");
        List<LogAdapter> consoleAdapters = adapters.stream()
                .filter(ConsoleLogAdapter.class::isInstance)
                .toList();
        action.accept(scoped(atomicEvents, consoleAdapters));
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
        worker.flush();
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }

        if (activeHandles.decrementAndGet() <= 0) {
            worker.close();
        }
    }

}
