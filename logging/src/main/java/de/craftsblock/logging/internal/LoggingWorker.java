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
            throw new IllegalStateException("Logging is shutting down");
        }

        queue.add(batch);
    }

    private void run() {
        while (accepting.get() || !queue.isEmpty()) {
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
            } catch (InterruptedException ignored) {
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
        String consoleLine = formatter.format(event, true);
        consoleLine = mutate(consoleLine);

        PrintStream destination = event.level() == LogLevel.ERROR
                || event.level() == LogLevel.EXCEPTION
                ? consoleErr
                : consoleOut;

        destination.println(consoleLine);

        if (fileAppender != null && event.destination() == LogDestination.BOTH) {
            String fileLine = formatter.format(event, false);
            fileLine = mutate(fileLine);
            fileAppender.append(fileLine);
        }
    }

    private String mutate(String line) {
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
        submit(LogBatch.barrier(latch::countDown));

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
    public synchronized void close() {
        if (!accepting.compareAndSet(true, false)) {
            join();
            return;
        }

        thread.interrupt();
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
