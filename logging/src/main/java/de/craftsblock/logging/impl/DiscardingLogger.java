package de.craftsblock.logging.impl;

import de.craftsblock.logging.Logger;
import de.craftsblock.logging.LoggerBuilder;
import de.craftsblock.logging.mutate.LogLineMutator;

import java.util.Objects;
import java.util.function.Consumer;

public final class DiscardingLogger implements Logger<DiscardingLogger> {

    private volatile boolean debug;

    private DiscardingLogger(LoggerBuilder<DiscardingLogger> builder) {
        this.debug = builder.debug();
    }

    private DiscardingLogger(boolean debug) {
        this.debug = debug;
    }

    public static LoggerBuilder<DiscardingLogger> newBuilder() {
        return new LoggerBuilder<>(DiscardingLogger::new);
    }

    public static DiscardingLogger newInstance() {
        return newBuilder().build();
    }

    public static DiscardingLogger newInstance(
            Consumer<LoggerBuilder<DiscardingLogger>> configurator
    ) {
        Objects.requireNonNull(configurator, "configurator");

        LoggerBuilder<DiscardingLogger> builder = newBuilder();
        configurator.accept(builder);

        return builder.build();
    }

    @Override
    public LoggerBuilder<DiscardingLogger> toBuilder() {
        return new LoggerBuilder<DiscardingLogger>(
                DiscardingLogger::new,
                false
        ).debug(debug);
    }

    @Override
    public void info(String text) {
    }

    @Override
    public void info(String format, Object... args) {
    }

    @Override
    public void warning(String text) {
    }

    @Override
    public void warning(String format, Object... args) {
    }

    @Override
    public void error(String text) {
    }

    @Override
    public void error(String format, Object... args) {
    }

    @Override
    public void error(Throwable throwable) {
        Objects.requireNonNull(throwable, "throwable");
    }

    @Override
    public void error(String message, Throwable throwable) {
        Objects.requireNonNull(throwable, "throwable");
    }

    @Override
    public void debug(String text) {
    }

    @Override
    public void debug(String format, Object... args) {
    }

    @Override
    public DiscardingLogger cloneWithName(String name) {
        return new DiscardingLogger(debug);
    }

    @Override
    public boolean isDebug() {
        return debug;
    }

    @Override
    public void setDebug(boolean debug) {
        this.debug = debug;
    }

    @Override
    public void atomic(Consumer<DiscardingLogger> action) {
        Objects.requireNonNull(action, "action").accept(this);
    }

    @Override
    public void consoleOnly(Consumer<DiscardingLogger> action) {
        Objects.requireNonNull(action, "action").accept(this);
    }

    @Override
    public void registerMutator(LogLineMutator mutator) {
        Objects.requireNonNull(mutator, "mutator");
    }

    @Override
    public void unregisterMutator(LogLineMutator mutator) {
    }

    @Override
    public void flush() {
    }

    @Override
    public void close() {
    }

}