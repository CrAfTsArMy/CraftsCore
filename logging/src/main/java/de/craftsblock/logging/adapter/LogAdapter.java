package de.craftsblock.logging.adapter;

import de.craftsblock.logging.internal.LogEvent;

import java.io.IOException;

public interface LogAdapter extends AutoCloseable {

    void append(LogEvent event, String consoleLine, String fileLine) throws IOException;

    default void flush() throws IOException {
    }

    @Override
    default void close() throws IOException {
        flush();
    }

    default boolean isPersistent() {
        return true;
    }

}
