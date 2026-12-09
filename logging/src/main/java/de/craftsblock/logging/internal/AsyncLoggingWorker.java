package de.craftsblock.logging.internal;

import de.craftsblock.logging.adapter.LogAdapter;
import de.craftsblock.logging.mutate.LogLineMutator;

import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

public final class AsyncLoggingWorker implements AutoCloseable {

    private final BlockingQueue<LogBatch> queue = new LinkedBlockingQueue<>();
    private final AtomicBoolean accepting = new AtomicBoolean(true);

    private final Thread thread;
    private final LogEventProcessor logEventProcessor;
    private final List<LogAdapter> adapters;

    public AsyncLoggingWorker(
            List<LogAdapter> adapters,
            List<LogLineMutator> mutators,
            LogFormatter logFormatter
    ) {
        this.logEventProcessor = new LogEventProcessor(mutators, logFormatter);
        this.adapters = List.copyOf(adapters);

        this.thread = new Thread(this::run, "CraftsCore-Logging");
        this.thread.setDaemon(true);
        this.thread.start();
    }

    public synchronized void submit(LogBatch batch) {
        if (accepting.get()) {
            queue.add(batch);
        }
    }

    private void run() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                LogBatch batch = queue.take();
                for (LogEvent event : batch.events()) {
                    logEventProcessor.process(event);
                }

                if (batch.barrier() != null) {
                    flushAdapters();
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
                failure.printStackTrace(System.err);
            }
        }

        flushAdapters();
    }

    private void flushAdapters() {
        for (LogAdapter adapter : adapters) {
            try {
                adapter.flush();
            } catch (Exception failure) {
                failure.printStackTrace(System.err);
            }
        }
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

        for (LogAdapter adapter : adapters) {
            try {
                adapter.close();
            } catch (Exception failure) {
                failure.printStackTrace(System.err);
            }
        }
    }

}
