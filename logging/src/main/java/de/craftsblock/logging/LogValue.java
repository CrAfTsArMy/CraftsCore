package de.craftsblock.logging;

import java.util.Objects;

public interface LogValue<C, F> {

    String SENSITIVE = "[SENSITIVE]";

    C value();

    F fileValue();

    static <T> Sensitive<T> sensitive(T value) {
        return new Sensitive<>(value);
    }

    final class Sensitive<T> implements LogValue<T, String> {

        private final T value;

        private Sensitive(T value) {
            this.value = value;
        }

        @Override
        public T value() {
            return value;
        }

        @Override
        public String fileValue() {
            return SENSITIVE;
        }

        @Override
        public String toString() {
            return SENSITIVE;
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(value);
        }

    }

}
