package net.sacredlabyrinth.phaed.simpleclans.loggers;

import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;

public final class CompositeBankLogger implements BankLogger {

    private final List<BankLogger> loggers;

    public CompositeBankLogger(@NotNull BankLogger... loggers) {
        this.loggers = Arrays.asList(loggers);
    }

    @Override
    public void log(BankLog log) {
        for (BankLogger logger : loggers) {
            logger.log(log);
        }
    }
}
