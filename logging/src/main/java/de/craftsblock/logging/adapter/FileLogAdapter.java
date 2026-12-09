package de.craftsblock.logging.adapter;

import de.craftsblock.logging.internal.FileAppender;
import de.craftsblock.logging.internal.LogEvent;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;

public final class FileLogAdapter implements LogAdapter {

    private final FileAppender appender;

    public FileLogAdapter(Path directory, int maxFiles) throws IOException {
        this.appender = new FileAppender(
                Objects.requireNonNull(directory, "directory"), maxFiles
        );
    }

    @Override
    public void append(LogEvent event, String consoleLine, String fileLine) throws IOException {
        appender.append(fileLine);
    }

    @Override
    public void flush() throws IOException {
        appender.flush();
    }

    @Override
    public void close() throws IOException {
        appender.close();
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.appender);
    }

}
