package de.craftsblock.logging;

import de.craftsblock.logging.internal.*;
import de.craftsblock.logging.mutate.LogLineMutator;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

public final class AsyncLogger implements Logger {

    private static final Object[] EMPTY_ARGS = new Object[0];

    private final LoggingWorker worker;
    private final List<LogLineMutator> mutators;
    private final AtomicInteger activeHandles;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private final boolean fileLogging;
    private final Path logDirectory;
    private final int maxLogFiles;

    private final String name;
    private final List<LogEvent> atomicEvents;
    private final LogDestination destination;

    private volatile boolean debug;

    private AsyncLogger(Builder builder) {
        this.fileLogging = builder.fileLogging;
        this.logDirectory = builder.logDirectory;
        this.maxLogFiles = builder.maxLogFiles;
        this.debug = builder.debug;
        this.name = builder.name;
        this.mutators = new CopyOnWriteArrayList<>(builder.mutators);
        this.activeHandles = new AtomicInteger(1);
        this.atomicEvents = null;
        this.destination = LogDestination.BOTH;

        FileAppender appender = null;
        if (builder.fileLogging) {
            try {
                appender = new FileAppender(builder.logDirectory, builder.maxLogFiles);
            } catch (IOException e) {
                throw new IllegalStateException("Could not initialize file logging", e);
            }
        }

        this.worker = new LoggingWorker(
                System.out,
                System.err,
                appender,
                new LogFormatter(),
                mutators
        );
    }

    private AsyncLogger(
            LoggingWorker worker,
            List<LogLineMutator> mutators,
            AtomicInteger activeHandles,
            boolean fileLogging,
            Path logDirectory,
            int maxLogFiles,
            boolean debug,
            String name,
            List<LogEvent> atomicEvents,
            LogDestination destination
    ) {
        this.worker = worker;
        this.mutators = mutators;
        this.activeHandles = activeHandles;
        this.fileLogging = fileLogging;
        this.logDirectory = logDirectory;
        this.maxLogFiles = maxLogFiles;
        this.debug = debug;
        this.name = name;
        this.atomicEvents = atomicEvents;
        this.destination = destination;
    }

    public static Builder newBuilder() {
        return new Builder();
    }

    public static AsyncLogger newInstance() {
        return newBuilder().build();
    }

    public static AsyncLogger newInstance(Consumer<Builder> configurator) {
        Objects.requireNonNull(configurator, "configurator");

        Builder builder = newBuilder();
        configurator.accept(builder);
        return builder.build();
    }

    public Builder toBuilder() {
        Builder builder = new Builder()
                .fileLogging(fileLogging)
                .logDirectory(logDirectory)
                .maxLogFiles(maxLogFiles)
                .debug(debug)
                .name(name);

        for (LogLineMutator mutator : mutators) {
            builder.mutator(mutator);
        }

        return builder;
    }

    private Logger scoped(List<LogEvent> collector, LogDestination destination) {
        return new AsyncLogger(
                worker,
                mutators,
                activeHandles,
                fileLogging,
                logDirectory,
                maxLogFiles,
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
    public Logger cloneWithName(String name) {
        if (closed.get()) {
            throw new IllegalStateException("Cannot clone a closed logger");
        }

        activeHandles.incrementAndGet();
        return new AsyncLogger(
                worker,
                mutators,
                activeHandles,
                fileLogging,
                logDirectory,
                maxLogFiles,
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
    public void atomic(Consumer<Logger> action) {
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
    public void consoleOnly(Consumer<Logger> action) {
        Objects.requireNonNull(action, "action");
        action.accept(scoped(atomicEvents, LogDestination.CONSOLE));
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

    public static final class Builder {

        private boolean fileLogging = true;
        private Path logDirectory = Path.of("logs");
        private int maxLogFiles = 10;
        private boolean debug = false;
        private String name = null;

        private final List<LogLineMutator> mutators = new CopyOnWriteArrayList<>();

        private Builder() {
        }

        public Builder fileLogging(boolean enabled) {
            this.fileLogging = enabled;
            return this;
        }

        public Builder logDirectory(Path directory) {
            this.logDirectory = Objects.requireNonNull(directory, "directory");
            return this;
        }

        public Builder maxLogFiles(int maximum) {
            if (maximum < 0) {
                throw new IllegalArgumentException("maximum cannot be negative");
            }

            this.maxLogFiles = maximum;
            return this;
        }

        public Builder debug(boolean enabled) {
            this.debug = enabled;
            return this;
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder mutator(LogLineMutator mutator) {
            mutators.add(Objects.requireNonNull(mutator, "mutator"));
            return this;
        }

        public AsyncLogger build() {
            return new AsyncLogger(this);
        }

    }

}
