package de.craftsblock.logging;

import de.craftsblock.logging.internal.FileAppender;
import de.craftsblock.logging.internal.LogFormatter;
import de.craftsblock.logging.internal.LoggingWorker;
import de.craftsblock.logging.mutate.LogLineMutator;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

public final class AsyncLogging implements AutoCloseable {

    private final LoggingWorker worker;

    private final List<LogLineMutator> mutators;

    private AsyncLogging(Builder builder) {
        this.mutators = new CopyOnWriteArrayList<>(
                builder.mutators
        );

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

    public Logger logger() {
        return new AsyncLogger(
                worker,
                true,
                null,
                null,
                LogDestination.BOTH
        );
    }

    public void registerMutator(LogLineMutator mutator) {
        mutators.add(Objects.requireNonNull(mutator));
    }

    public void unregisterMutator(LogLineMutator mutator) {
        mutators.remove(mutator);
    }

    public void flush() {
        worker.flush();
    }

    @Override
    public void close() {
        worker.close();
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {

        private boolean fileLogging = true;
        private Path logDirectory = Path.of("logs");
        private int maxLogFiles = 10;

        private final List<LogLineMutator> mutators = new CopyOnWriteArrayList<>();

        public Builder fileLogging(boolean enabled) {
            this.fileLogging = enabled;
            return this;
        }

        public Builder logDirectory(Path directory) {
            this.logDirectory = Objects.requireNonNull(directory);
            return this;
        }

        public Builder maxLogFiles(int maximum) {
            if (maximum < 0) {
                throw new IllegalArgumentException("maximum cannot be negative");
            }

            this.maxLogFiles = maximum;
            return this;
        }

        public Builder mutator(LogLineMutator mutator) {
            mutators.add(Objects.requireNonNull(mutator));
            return this;
        }

        public AsyncLogging build() {
            return new AsyncLogging(this);
        }

    }

}
