package de.craftsblock.logging.internal;

import java.util.List;

public record LogBatch(
        List<LogEvent> events,
        Runnable barrier,
        boolean shutdown
) {

    public LogBatch {
        events = List.copyOf(events);
    }

    public static LogBatch ofEvents(List<LogEvent> events) {
        return new LogBatch(events, null, false);
    }

    public static LogBatch ofBarrier(Runnable action) {
        return new LogBatch(List.of(), action, false);
    }

    public static LogBatch ofShutdown() {
        return new LogBatch(List.of(), null, true);
    }

}
