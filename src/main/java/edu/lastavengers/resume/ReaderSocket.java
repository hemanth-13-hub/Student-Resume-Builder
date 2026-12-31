package edu.lastavengers.resume;

import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.channels.Channels;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.file.Files;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/** Private Linux socket shared only by the web and reader containers. */
final class ReaderSocket {
    private static final ScheduledThreadPoolExecutor TIMER =
        new ScheduledThreadPoolExecutor(1, Thread.ofPlatform().daemon().factory());
    static {
        TIMER.setRemoveOnCancelPolicy(true);
    }

    // Close blocked reads and writes even when a peer hangs halfway through a request.
    private static Closeable deadline(SocketChannel channel) {
        var timer = TIMER.schedule(() -> {
            try { channel.close(); } catch (IOException ignored) {}
        }, 16, TimeUnit.SECONDS);
        return () -> timer.cancel(false);
    }

    static DocumentReader.Result request(String path, byte[] bytes, boolean pdf) {
        if (path.isBlank()) throw unavailable();
        try (var channel = SocketChannel.open(StandardProtocolFamily.UNIX);
             var timeout = deadline(channel)) {
            channel.connect(UnixDomainSocketAddress.of(path));
            var out = new DataOutputStream(Channels.newOutputStream(channel));
            out.writeBoolean(pdf);
            out.writeInt(bytes.length);
            out.write(bytes);
            var in = new DataInputStream(Channels.newInputStream(channel));
            if (!in.readBoolean()) throw new IllegalArgumentException(DocumentReader.BAD_FILE);
            return DocumentReader.readResult(in);
        } catch (IOException | UnsupportedOperationException unavailable) {
            throw unavailable();
        }
    }

    private static IllegalArgumentException unavailable() {
        return new IllegalArgumentException("The document reader is unavailable. Paste your résumé text or try again later.");
    }

    static void serve() throws IOException {
        var address = UnixDomainSocketAddress.of("/ipc/reader.sock");
        var slots = new Semaphore(2);
        try (var server = ServerSocketChannel.open(StandardProtocolFamily.UNIX)) {
            Files.deleteIfExists(address.getPath());
            server.bind(address, 2);
            while (true) {
                var client = server.accept();
                if (!slots.tryAcquire()) {
                    client.close();
                    continue;
                }
                Thread.startVirtualThread(() -> {
                    try (client; var timeout = deadline(client)) {
                        handle(client);
                    } catch (IOException disconnected) {
                        // Discard this request without logging any student data.
                    } finally {
                        slots.release();
                    }
                });
            }
        }
    }

    private static void handle(SocketChannel channel) throws IOException {
        var in = new DataInputStream(Channels.newInputStream(channel));
        boolean pdf = in.readBoolean();
        int length = in.readInt();
        if (length <= 0 || length >= DocumentReader.LIMIT) return;
        byte[] bytes = new byte[length];
        in.readFully(bytes);
        var out = new DataOutputStream(Channels.newOutputStream(channel));
        DocumentReader.Result result;
        try {
            result = DocumentReader.parse(bytes, pdf);
        } catch (IllegalArgumentException tooLong) {
            result = new DocumentReader.Result("", -1, java.util.List.of());
        } catch (IOException invalid) {
            out.writeBoolean(false);
            return;
        }
        out.writeBoolean(true);
        DocumentReader.writeResult(out, result);
    }
}
