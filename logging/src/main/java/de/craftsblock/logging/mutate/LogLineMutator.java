package de.craftsblock.logging.mutate;

@FunctionalInterface
public interface LogLineMutator {

    String mutate(String line);

}
