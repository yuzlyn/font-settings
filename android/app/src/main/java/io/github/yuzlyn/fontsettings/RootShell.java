package io.github.yuzlyn.fontsettings;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.util.function.LongConsumer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * Runs one command through {@code su -c} and captures the merged output.
 * The bridge is intentionally stateless: every command gets a fresh root shell,
 * which keeps the app robust across KernelSU/Magisk/APatch without requiring a
 * persistent pty.
 */
final class RootShell {
    /** Bound command output even if a module misbehaves. */
    private static final int MAX_OUTPUT = 8 * 1024 * 1024;

    static final class Result {
        final int code;
        final String output;

        Result(int code, String output) {
            this.code = code;
            this.output = output;
        }
    }

    private RootShell() {
    }

    static Result run(String command, long timeoutMs) {
        return run(command, timeoutMs, null, null);
    }

    static Result run(String command, long timeoutMs, File source, LongConsumer progress) {
        Process process;
        try {
            process = new ProcessBuilder("su", "-c", command)
                    .redirectErrorStream(true)
                    .start();
        } catch (Exception error) {
            return new Result(127, String.valueOf(error.getMessage()));
        }

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        final boolean[] overflow = {false};
        Thread reader = new Thread(() -> {
            byte[] chunk = new byte[8192];
            try (InputStream input = process.getInputStream()) {
                int read;
                while ((read = input.read(chunk)) != -1) {
                    if (buffer.size() + read > MAX_OUTPUT) {
                        overflow[0] = true;
                        process.destroy();
                        return;
                    }
                    buffer.write(chunk, 0, read);
                }
            } catch (Exception ignored) {
                // The process was destroyed (timeout/overflow) or the pipe closed.
            }
        }, "font-settings-stdout");
        reader.setDaemon(true);
        reader.start();

        // Drain output concurrently so a full pipe cannot stall the timeout.
        final Exception[] transferError = {null};
        Thread writer = new Thread(() -> {
            try (OutputStream out = process.getOutputStream()) {
                if (source == null) return;
                try (InputStream input = new FileInputStream(source)) {
                    byte[] bytes = new byte[256 * 1024];
                    int n;
                    long sent = 0;
                    while ((n = input.read(bytes)) != -1) {
                        out.write(bytes, 0, n);
                        sent += n;
                        if (progress != null) progress.accept(sent);
                    }
                }
            } catch (Exception e) {
                transferError[0] = e;
            }
        }, "font-settings-stdin");
        writer.setDaemon(true);
        writer.start();
        try {
            if (!process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
                process.destroy();
                return new Result(124, "KSU_BRIDGE_TIMEOUT");
            }
            writer.join(1000);
            reader.join(1000);
            if (writer.isAlive() || reader.isAlive()) return new Result(124, "pipe_timeout");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            process.destroy();
            return new Result(130, "interrupted");
        }

        if (overflow[0]) {
            return new Result(125, "output_too_large");
        }
        String output = new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        if (source != null && process.exitValue() == 0 && transferError[0] != null) {
            return new Result(126, transferError[0].toString());
        }
        return new Result(process.exitValue(), output);
    }
}
