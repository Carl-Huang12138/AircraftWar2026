package edu.hitsz;

import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import static java.nio.charset.StandardCharsets.UTF_8;

/** A single writer preserves the order of score updates, death and heartbeats. */
final class OnlineClient implements AutoCloseable {
    private static final int PORT = 19055;
    private static final int TIMEOUT_MS = 15_000;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ScheduledExecutorService writer = Executors.newSingleThreadScheduledExecutor();
    private final Socket socket = new Socket();
    private final Consumer<String> listener;
    private PrintWriter out;
    private volatile boolean closed;

    OnlineClient(String host, String request, Consumer<String> listener) {
        this.listener = listener;
        new Thread(() -> read(host, request), "BattleReader").start();
    }

    private void read(String host, String request) {
        try {
            socket.connect(new InetSocketAddress(host, PORT), 5000);
            socket.setSoTimeout(TIMEOUT_MS);
            socket.setTcpNoDelay(true);
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), UTF_8), true);
            out.println(request);
            synchronized (this) {
                if (closed) return;
                writer.scheduleWithFixedDelay(() -> out.println("PING"), 4, 4, TimeUnit.SECONDS);
            }
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), UTF_8));
            for (String line; (line = in.readLine()) != null;) {
                if (line.equals("PONG")) continue;
                if (!valid(line, request.startsWith("RANK "))) break;
                deliver(line);
                if (line.startsWith("END ") || line.startsWith("RANKS ") || line.equals("LEFT")) return;
            }
        } catch (IOException ignored) {
            // Timeout, disconnect and connection refusal all return to the menu.
        }
        // END、LEFT 和 RANKS 已在循环中返回，只有异常断开或无效消息走到这里。
        if (!closed) deliver("DISCONNECTED");
    }

    private boolean valid(String line, boolean ranking) {
        if (ranking) return line.startsWith("RANKS ");
        return line.equals("WAIT") || line.equals("LEFT")
                || line.matches("START .{1,12}")
                || line.matches("(SCORE|DEAD) [0-9]{1,9}")
                || line.matches("END [0-9]{1,9} [0-9]{1,9} (OK|UNSAVED)");
    }

    private void deliver(String line) {
        main.post(() -> {
            if (!closed) listener.accept(line);
        });
    }

    synchronized void send(String line) {
        if (!closed) writer.execute(() -> out.println(line));
    }

    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        writer.shutdownNow();
        try { socket.close(); } catch (IOException ignored) { }
    }
}
