package de.craftsblock.logging.internal;

import java.util.List;

public record LogBatch(
        List<LogEvent> events,
        Runnable barrier
) {

    public LogBatch {
        events = List.copyOf(events);
    }

    public static LogBatch events(List<LogEvent> events) {
        return new LogBatch(events, null);
    }

    public static LogBatch barrier(Runnable action) {
        return new LogBatch(List.of(), action);
    }

}
