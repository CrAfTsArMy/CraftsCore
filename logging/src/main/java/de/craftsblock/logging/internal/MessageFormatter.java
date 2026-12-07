package de.craftsblock.logging.internal;

import de.craftsblock.logging.LogValue;

public final class MessageFormatter {

    private MessageFormatter() {
    }

    public static FormattedMessage format(String template, Object... arguments) {
        String safeTemplate = String.valueOf(template);
        if (arguments == null || arguments.length == 0) {
            return new FormattedMessage(
                    safeTemplate,
                    safeTemplate
            );
        }

        Object[] consoleArgs = new Object[arguments.length];
        Object[] fileArgs = new Object[arguments.length];

        for (int i = 0; i < arguments.length; i++) {
            Object value = arguments[i];

            if (value instanceof LogValue<?, ?> logValue) {
                consoleArgs[i] = logValue.value();
                fileArgs[i] = logValue.fileValue();
            } else {
                consoleArgs[i] = value;
                fileArgs[i] = value;
            }
        }

        try {

            return new FormattedMessage(
                    String.format(safeTemplate, consoleArgs),
                    String.format(safeTemplate, fileArgs)
            );

        } catch (RuntimeException formattingFailure) {
            return new FormattedMessage(safeTemplate, safeTemplate);
        }
    }

}
