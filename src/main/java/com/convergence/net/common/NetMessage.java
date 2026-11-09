package com.convergence.net.common;

import java.util.Arrays;
import java.util.StringJoiner;

/**
 * OWNER: Rathishan M. (networking).
 * One protocol line as an object: COMMAND arg1 arg2 ...
 * Immutable value object: parse() reads a received line, format() builds a line to send.
 */
public final class NetMessage {

    private final String raw;
    private final String command;
    private final String[] args;

    private NetMessage(String raw, String command, String[] args) {
        this.raw = raw;
        this.command = command;
        this.args = args;
    }

    /** Reads one received line. A null or blank line gives the command "". */
    public static NetMessage parse(String line) {
        String text = line == null ? "" : line.strip();
        if (text.isEmpty()) return new NetMessage("", "", new String[0]);
        String[] parts = text.split(" +");
        // Keep the cleaned line (single spaces), so toString() always gives a valid protocol line.
        return new NetMessage(String.join(" ", parts), parts[0], Arrays.copyOfRange(parts, 1, parts.length));
    }

    /** Builds one line to send. Line breaks inside arguments become spaces, so it stays ONE line. */
    public static String format(String command, Object... args) {
        StringJoiner line = new StringJoiner(" ");
        line.add(command);
        for (Object arg : args) line.add(String.valueOf(arg).replaceAll("\\R", " "));
        return line.toString();
    }

    public String command() { return command; }

    public int argCount() { return args.length; }

    /** Argument at this position, or "" if it is missing. */
    public String arg(int index) {
        return index >= 0 && index < args.length ? args[index] : "";
    }

    /** Argument as a number, or the fallback if it is missing or not a number. */
    public int argInt(int index, int fallback) {
        try {
            return Integer.parseInt(arg(index));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @Override
    public String toString() { return raw; }
}
