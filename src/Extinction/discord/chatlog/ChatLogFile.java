// A match server's chat.log: written there line by line, read on the hub from where the last read stopped.
package Extinction.discord.chatlog;

import Extinction.shared.PluginLog;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.io.RandomAccessFile;
import java.util.function.Consumer;

// The writer, on a match server: one line per event - the console log's time, a tab, the text. The hub cuts
// everything up to the first tab, so that shape must stay. The match server only appends and never talks to
// Discord; the hub deletes an old file when it spawns the server.
public final class ChatLogFile {

    private static final File FILE = new File("chat.log");

    private static final DateTimeFormatter CONSOLE_TIME =
            DateTimeFormatter.ofPattern("MM-dd-yyyy HH:mm:ss");

    private boolean writeFailed;

    public synchronized void append(String line) {
        if (line == null || line.isBlank()) {
            return;
        }

        String record = CONSOLE_TIME.format(LocalDateTime.now())
                + "\t"
                + line.replace('\n', ' ').replace('\r', ' ')
                + "\n";

        try {
            Files.write(
                    FILE.toPath(),
                    record.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
            writeFailed = false;
        } catch (Exception exception) {
            // Once per streak: a full disk must not flood the worker log with
            // one error per chat message.
            if (!writeFailed) {
                writeFailed = true;
                PluginLog.err(
                        "Could not append to chat.log: @",
                        exception.getMessage()
                );
            }
        }
    }

    // The hub's reader: each chat.log from where the last read stopped. Two callers - the status poll's thread
    // and the main thread at a match's end - so one lock covers reading and handing on: nothing is read twice
    // or out of order. The place is reset at a port's spawn and kept until then; a late read finds nothing new.
    public static final class ChatLogTail {

        /** More than a chat file ever holds; guards against reading junk whole. */
        private static final int MAX_DRAIN_BYTES = 256 * 1024;

        private final java.util.Map<Integer, Long> offsetsByPort =
                new java.util.HashMap<>();

        /** A fresh worker spawned on this port; its file starts over. */
        public synchronized void reset(int port) {
            offsetsByPort.remove(port);
        }

        /**
         * Reads the file's new complete lines and hands each to the sink, minus
         * the timestamp prefix. A trailing half-written line stays for the next
         * drain, so a line is never delivered torn.
         */
        public synchronized void drain(
                int port,
                File chatFile,
                Consumer<String> lineSink
        ) {
            if (chatFile == null || !chatFile.exists()) {
                return;
            }

            long offset = offsetsByPort.getOrDefault(port, 0L);
            long length = chatFile.length();

            if (length < offset) {
                // Recreated behind our back; start over rather than read garbage.
                offset = 0L;
            }

            if (length <= offset) {
                return;
            }

            byte[] data;
            int read;

            try (RandomAccessFile file = new RandomAccessFile(chatFile, "r")) {
                file.seek(offset);
                data = new byte[(int) Math.min(length - offset, MAX_DRAIN_BYTES)];
                read = file.read(data);
            } catch (Exception exception) {
                return;
            }

            if (read <= 0) {
                return;
            }

            int consumed = lastNewlineIndex(data, read) + 1;

            if (consumed <= 0) {
                return;
            }

            offsetsByPort.put(port, offset + consumed);

            String block = new String(data, 0, consumed, StandardCharsets.UTF_8);

            for (String raw : block.split("\n")) {
                String line = stripTimestamp(raw.replace("\r", "")).trim();

                if (!line.isEmpty()) {
                    lineSink.accept(line);
                }
            }
        }

        private static int lastNewlineIndex(byte[] data, int read) {
            for (int index = read - 1; index >= 0; index--) {
                if (data[index] == '\n') {
                    return index;
                }
            }

            return -1;
        }

        /** Drops the {@code MM-dd-yyyy HH:mm:ss<TAB>} prefix the worker wrote. */
        private static String stripTimestamp(String line) {
            int tab = line.indexOf('\t');

            return tab < 0 ? line : line.substring(tab + 1);
        }
    }
}
