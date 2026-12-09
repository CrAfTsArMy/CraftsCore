package de.craftsblock.logging.adapter;

import de.craftsblock.logging.LogLevel;
import de.craftsblock.logging.internal.LogEvent;

import java.io.PrintStream;
import java.util.Objects;

public final class ConsoleLogAdapter implements LogAdapter {

    private final PrintStream out;
    private final PrintStream err;

    public ConsoleLogAdapter() {
        this(System.out, System.err);
    }

    public ConsoleLogAdapter(PrintStream out, PrintStream err) {
        this.out = Objects.requireNonNull(out, "out");
        this.err = Objects.requireNonNull(err, "err");
    }

    @Override
    public void append(LogEvent event, String consoleLine, String fileLine) {
        PrintStream stream = event.level() == LogLevel.ERROR
                || event.level() == LogLevel.EXCEPTION ? err : out;
        stream.println(consoleLine);
    }

    @Override
    public boolean isPersistent() {
        return false;
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.out, this.err);
    }

}
