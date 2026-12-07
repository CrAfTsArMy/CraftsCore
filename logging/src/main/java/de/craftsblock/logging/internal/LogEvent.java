package de.craftsblock.logging.internal;

import de.craftsblock.logging.LogDestination;
import de.craftsblock.logging.LogLevel;

import java.time.OffsetDateTime;

public record LogEvent(
        OffsetDateTime timestamp,
        LogLevel level,
        String loggerName,
        String threadName,
        String template,
        Object[] arguments,
        LogDestination destination
) {
}
