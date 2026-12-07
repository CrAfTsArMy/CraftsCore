package de.craftsblock.logging;

import de.craftsblock.logging.internal.*;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

final class AsyncLogger implements Logger {

    private final LoggingWorker worker;
    private final String name;
    private final List<LogEvent> atomicEvents;
    private final LogDestination destination;

    private boolean debug;

    AsyncLogger(
            LoggingWorker worker,
            boolean debug,
            String name,
            List<LogEvent> atomicEvents,
            LogDestination destination
    ) {

        this.worker = worker;
        this.debug = debug;
        this.name = name;
        this.atomicEvents = atomicEvents;
        this.destination = destination;
    }

    private Logger scoped(List<LogEvent> collector, LogDestination destination) {
        return new AsyncLogger(
                worker,
                debug,
                name,
                collector,
                destination
        );
    }

    private void log(
            LogLevel level,
            String template,
            Object... args
    ) {
        if (level == LogLevel.DEBUG && !debug) {
            return;
        }

        FormattedMessage message = MessageFormatter.format(template, args);
        String threadName = Thread.currentThread()
                .getName()
                .replaceFirst("CraftsNet(\\s+)?", "");

        String effectiveName = name != null
                ? name
                : threadName;

        LogEvent event = new LogEvent(
                OffsetDateTime.now(),
                level,
                effectiveName,
                threadName,
                message.console(),
                message.file(),
                destination
        );

        if (atomicEvents != null) {
            atomicEvents.add(event);
        } else {
            worker.submit(LogBatch.events(List.of(event)));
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
        return new AsyncLogger(
                worker,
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
                worker.submit(LogBatch.events(events));
            }
        }
    }

    @Override
    public void consoleOnly(Consumer<Logger> action) {
        Objects.requireNonNull(action, "action");

        action.accept(scoped(atomicEvents, LogDestination.CONSOLE));
    }

    @Override
    public void flush() {
        worker.flush();
    }

}
