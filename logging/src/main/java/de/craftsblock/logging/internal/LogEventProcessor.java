package de.craftsblock.logging.internal;

import de.craftsblock.logging.adapter.LogAdapter;
import de.craftsblock.logging.mutate.LogLineMutator;

import java.util.List;

public class LogEventProcessor {

    private final List<LogLineMutator> mutators;
    private final LogFormatter formatter;

    public LogEventProcessor(List<LogLineMutator> mutators, LogFormatter formatter) {
        this.mutators = mutators;
        this.formatter = formatter;
    }

    public void process(LogEvent event) throws Exception {
        for (LogAdapter adapter : event.adapters()) {
            String message = MessageFormatter.format(
                    event.template(),
                    event.arguments(),
                    adapter
            );

            String formatted = formatter == null
                    ? message
                    : formatter.format(event, message);

            String line = mutate(formatted);
            adapter.append(event, line, line);
        }
    }

    private String mutate(String line) {
        String current = line;
        for (LogLineMutator mutator : mutators) {
            String changed = mutator.mutate(current);

            if (changed != null) {
                current = changed;
            }
        }

        return current;
    }

}
