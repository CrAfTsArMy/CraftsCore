package de.craftsblock.logging.internal;

import de.craftsblock.logging.LogDestination;
import de.craftsblock.logging.LogLevel;
import de.craftsblock.logging.mutate.LogLineMutator;

import java.io.PrintStream;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

public final class LoggingWorker implements AutoCloseable {

    private final BlockingQueue<LogBatch> queue = new LinkedBlockingQueue<>();
    private final AtomicBoolean accepting = new AtomicBoolean(true);

    private final Thread thread;

    private final PrintStream consoleOut;
    private final PrintStream consoleErr;

    private final FileAppender fileAppender;

    private final LogFormatter formatter;
    private final List<LogLineMutator> mutators;

    public LoggingWorker(
            PrintStream consoleOut,
            PrintStream consoleErr,
            FileAppender fileAppender,
            LogFormatter formatter,
            List<LogLineMutator> mutators
    ) {
        this.consoleOut = consoleOut;
        this.consoleErr = consoleErr;
        this.fileAppender = fileAppender;
        this.formatter = formatter;
        this.mutators = mutators;

        this.thread = new Thread(
                this::run,
                "CraftsCore-Logging"
        );

        this.thread.setDaemon(true);
        this.thread.start();
    }

    public synchronized void submit(LogBatch batch) {
        if (!accepting.get()) {
            return;
        }

        queue.add(batch);
    }

    private void run() {
        while (true) {
            try {
                LogBatch batch = queue.take();
                for (LogEvent event : batch.events()) {
                    process(event);
                }

                if (batch.barrier() != null) {
                    if (fileAppender != null) {
                        fileAppender.flush();
                    }

                    batch.barrier().run();
                }

                if (batch.shutdown()) {
                    break;
                }
            } catch (InterruptedException ignored) {
                if (!accepting.get() && queue.isEmpty()) {
                    break;
                }
            } catch (Throwable failure) {
                failure.printStackTrace(consoleErr);
            }
        }

        try {
            if (fileAppender != null) {
                fileAppender.flush();
            }
        } catch (Exception failure) {
            failure.printStackTrace(consoleErr);
        }
    }

    private void process(LogEvent event) throws Exception {
        FormattedMessage formatted = MessageFormatter.format(event.template(), event.arguments());

        String consoleLine = formatter.format(event, formatted.console());
        consoleLine = mutate(consoleLine);

        PrintStream destination = event.level() == LogLevel.ERROR
                || event.level() == LogLevel.EXCEPTION
                ? consoleErr
                : consoleOut;

        destination.println(consoleLine);

        if (fileAppender != null && event.destination() == LogDestination.BOTH) {
            String fileLine = formatter.format(event, formatted.file());
            fileLine = mutate(fileLine);
            fileAppender.append(fileLine);
        }
    }

    private String mutate(String line) {
        if (mutators.isEmpty()) {
            return line;
        }

        String current = line;
        for (LogLineMutator mutator : mutators) {
            String changed = mutator.mutate(current);

            if (changed != null) {
                current = changed;
            }
        }

        return current;
    }

    public void flush() {
        if (!accepting.get()) {
            join();
            return;
        }

        CountDownLatch latch = new CountDownLatch(1);
        synchronized (this) {
            if (!accepting.get()) {
                join();
                return;
            }

            queue.add(LogBatch.ofBarrier(latch::countDown));
        }

        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while flushing logs", e);
        }
    }

    private void join() {
        try {
            thread.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while stopping logger", e);
        }
    }

    @Override
    public void close() {
        synchronized (this) {
            if (!accepting.compareAndSet(true, false)) {
                join();
                return;
            }

            queue.add(LogBatch.ofShutdown());
        }

        join();

        try {
            if (fileAppender != null) {
                fileAppender.close();
            }
        } catch (Exception failure) {
            failure.printStackTrace(consoleErr);
        }
    }

}
