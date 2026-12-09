package de.craftsblock.logging.internal;

import de.craftsblock.logging.LogValue;
import de.craftsblock.logging.adapter.LogAdapter;

public final class MessageFormatter {

    private MessageFormatter() {
    }

    public static String format(
            String template,
            Object[] arguments,
            LogAdapter adapter
    ) {
        String safeTemplate = String.valueOf(template);
        if (arguments == null || arguments.length == 0) {
            return safeTemplate;
        }

        Object[] resolvedArguments = new Object[arguments.length];
        for (int i = 0; i < arguments.length; i++) {
            Object value = arguments[i];

            if (value instanceof LogValue<?> logValue) {
                resolvedArguments[i] = logValue.value(adapter);
            } else {
                resolvedArguments[i] = value;
            }
        }

        try {
            return String.format(safeTemplate, resolvedArguments);
        } catch (RuntimeException formattingFailure) {
            return safeTemplate;
        }
    }

}