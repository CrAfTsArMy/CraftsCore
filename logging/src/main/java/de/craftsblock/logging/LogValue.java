package de.craftsblock.logging;

import de.craftsblock.logging.adapter.LogAdapter;

import java.util.Objects;

public interface LogValue<T> {

    String SENSITIVE = "[SENSITIVE]";

    T value(LogAdapter logAdapter);

    static Sensitive sensitive(Object value) {
        return new Sensitive(value);
    }

    final class Sensitive implements LogValue<Object> {

        private final Object value;

        private Sensitive(Object value) {
            this.value = value;
        }

        @Override
        public Object value(LogAdapter adapter) {
            return adapter.isPersistent() ? SENSITIVE : value;
        }

        public String sensitive() {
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