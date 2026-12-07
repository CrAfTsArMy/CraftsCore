package de.craftsblock.logging;

import java.util.Objects;

public final class LogValue {

    private static final String REDACTED = "<REDACTED>";

    private LogValue() {
    }

    public static <T> Sensitive<T> sensitive(T value) {
        return new Sensitive<>(value);
    }

    public static final class Sensitive<T> {

        private final T value;

        private Sensitive(T value) {
            this.value = value;
        }

        public T value() {
            return value;
        }

        String consoleValue() {
            return String.valueOf(value);
        }

        String fileValue() {
            return REDACTED;
        }

        @Override
        public String toString() {
            return REDACTED;
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(value);
        }

    }

}
