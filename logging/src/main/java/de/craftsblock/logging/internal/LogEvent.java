package de.craftsblock.logging.internal;

import de.craftsblock.logging.LogLevel;
import de.craftsblock.logging.adapter.LogAdapter;
import java.time.OffsetDateTime;
import java.util.List;

public record LogEvent(
        OffsetDateTime timestamp,
        LogLevel level,
        String loggerName,
        String threadName,
        String template,
        Object[] arguments,
        List<LogAdapter> adapters
) {
    public LogEvent {
        arguments = arguments.clone();
        adapters = List.copyOf(adapters);
    }
}
