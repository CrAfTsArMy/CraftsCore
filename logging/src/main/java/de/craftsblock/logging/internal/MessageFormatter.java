package de.craftsblock.logging.internal;

import de.craftsblock.logging.LogValue;

public final class MessageFormatter {

    private MessageFormatter() {
    }

    public static FormattedMessage format(
            String template,
            Object... arguments
    ) {

        String safeTemplate = String.valueOf(template);

        if (arguments == null || arguments.length == 0) {
            return new FormattedMessage(
                    safeTemplate,
                    safeTemplate
            );
        }

        if (safeTemplate.contains("{}")) {
            StringBuilder console = new StringBuilder();
            StringBuilder file = new StringBuilder();

            int arg = 0;
            int cursor = 0;

            while (true) {
                int marker = safeTemplate.indexOf("{}", cursor);
                if (marker < 0) {
                    break;
                }

                console.append(safeTemplate, cursor, marker);
                file.append(safeTemplate, cursor, marker);

                if (arg < arguments.length) {
                    Object value = arguments[arg++];

                    console.append(consoleValue(value));
                    file.append(fileValue(value));
                } else {
                    console.append("{}");
                    file.append("{}");
                }

                cursor = marker + 2;
            }

            console.append(safeTemplate.substring(cursor));
            file.append(safeTemplate.substring(cursor));

            while (arg < arguments.length) {
                Object value = arguments[arg++];

                console.append(' ').append(consoleValue(value));
                file.append(' ').append(fileValue(value));
            }

            return new FormattedMessage(
                    console.toString(),
                    file.toString()
            );
        }

        Object[] consoleArgs = new Object[arguments.length];
        Object[] fileArgs = new Object[arguments.length];

        for (int i = 0; i < arguments.length; i++) {
            Object value = arguments[i];

            consoleArgs[i] = value instanceof LogValue.Sensitive<?> sensitive
                    ? sensitive.value()
                    : value;

            fileArgs[i] = value instanceof LogValue.Sensitive<?>
                    ? "<REDACTED>"
                    : value;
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

    private static String consoleValue(Object value) {
        return value instanceof LogValue.Sensitive<?> sensitive
                ? String.valueOf(sensitive.value())
                : String.valueOf(value);
    }

    private static String fileValue(Object value) {
        return value instanceof LogValue.Sensitive<?>
                ? "<REDACTED>"
                : String.valueOf(value);
    }

}
