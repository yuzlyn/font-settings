package io.github.yuzlyn.fontsettings;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * Runs one command through {@code su -c} and captures the merged output.
 * The bridge is intentionally stateless: every command gets a fresh root shell,
 * which keeps the app robust across KernelSU/Magisk/APatch without requiring a
 * persistent pty.
 */
final class RootShell {
    /** Keep the JS bridge well below WebView's string limits. */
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

        try {
            if (!process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
                process.destroy();
                return new Result(124, "KSU_BRIDGE_TIMEOUT");
            }
            reader.join(1000);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            process.destroy();
            return new Result(130, "interrupted");
        }

        if (overflow[0]) {
            return new Result(125, "output_too_large");
        }
        String output = new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        return new Result(process.exitValue(), output);
    }
}
