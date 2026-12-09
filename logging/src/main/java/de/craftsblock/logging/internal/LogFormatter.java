package de.craftsblock.logging.internal;

import java.time.format.DateTimeFormatter;

public final class LogFormatter {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final boolean ascii;

    private LogFormatter(boolean ascii) {
        this.ascii = ascii;
    }

    public String format(LogEvent event, String message) {
        if (ascii) {
            return "\u001b[38;5;228m" + event.timestamp().format(TIME) +
                    "\u001b[0m " + event.level().getPrefix() +
                    "\u001b[38;5;219m|\u001b[0m " +
                    "\u001b[36m" + event.loggerName() + "\u001b[0m" +
                    "\u001b[38;5;252m: " + message + "\u001b[0m";
        }

        String name = event.loggerName();
        if (name != null) {
            return name + ": " + message;
        }

        return message;
    }

    public static LogFormatter ascii() {
        return new LogFormatter(true);
    }

    public static LogFormatter plain() {
        return new LogFormatter(false);
    }

}
