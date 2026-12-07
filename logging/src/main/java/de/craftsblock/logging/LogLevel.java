package de.craftsblock.logging;

public enum LogLevel {

    DEBUG("\u001b[38;5;147mDEBUG\t\u001b[0m"),
    INFO("\u001b[34;1mINFO\t\u001b[0m"),
    WARNING("\u001b[33mWARN\t\u001b[0m"),
    ERROR("\u001b[31;1mERROR\t\u001b[0m"),
    EXCEPTION("\u001b[31;1mFATAL\t\u001b[0m");

    private final String prefix;

    LogLevel(String prefix) {
        this.prefix = prefix;
    }

    public String getPrefix() {
        return prefix;
    }

}
