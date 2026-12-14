import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.concurrent.Executors;
import static java.nio.charset.StandardCharsets.UTF_8;

/** JDK 21. One UTF-8 line per message. The default listener is local to this PC. */
public final class BattleServer {
    private static final int PORT = 19055;
    private static final int TOP_LIMIT = 10;
    private static final Set<String> MODES = Set.of("EASY", "MEDIUM", "HARD");
    private static final Map<String, Player> waiting = new HashMap<>();
    private static final Path DATA = Path.of("online-scores.tsv");
    private static final Map<String, List<Entry>> boards = new HashMap<>();
    private record Entry(String name, int score) {}

    private static synchronized void add(String mode, String name, int score) {
        List<Entry> rows = boards.computeIfAbsent(mode, k -> new ArrayList<>());
        rows.add(new Entry(name, score));
        rows.sort(Comparator.comparingInt(Entry::score).reversed());
        if (rows.size() > TOP_LIMIT) rows.remove(TOP_LIMIT);
    }

    private static synchronized String ranks(String mode) {
        StringJoiner result = new StringJoiner("\t");
        int place = 0;
        for (Entry e : boards.getOrDefault(mode, List.of())) {
            result.add(++place + ".   " + e.name + "     " + e.score + " 分");
        }
        return "RANKS " + result;
    }

    private static synchronized boolean save(Player a, Player b) {
        try {
            Files.writeString(DATA, a.row() + b.row(), UTF_8, StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
            add(a.mode, a.name, a.score);
            add(b.mode, b.name, b.score);
            return true;
        } catch (IOException ex) {
            System.err.println(ex);
            return false;
        }
    }

    private static final class Player {
        final String mode, name;
        final PrintWriter out;
        Player peer;
        int score;
        boolean dead, ended;

        Player(String mode, String name, PrintWriter out) {
            this.mode = mode;
            this.name = name;
            this.out = out;
        }

        String row() { return mode + "\t" + name + "\t" + score + "\n"; }

        void join() {
            synchronized (waiting) {
                peer = waiting.remove(mode);
                if (peer == null) {
                    waiting.put(mode, this);
                    out.println("WAIT");
                } else {
                    peer.peer = this;
                    peer.out.println("START " + name);
                    out.println("START " + peer.name);
                }
            }
        }

        // Both players' updates and disconnects use the same lock as pairing.
        boolean update(String line) {
            synchronized (waiting) {
                if (ended || peer == null || dead) return false;
                String[] parts = line.split(" ", 2);
                if (parts.length != 2 || !Set.of("SCORE", "DEAD").contains(parts[0])) return false;
                int next = Integer.parseInt(parts[1]);
                if (next < score || next > 999_999_999) return false;
                score = next;
                dead = parts[0].equals("DEAD");
                if (dead && peer.dead) {
                    ended = peer.ended = true;
                    String status = save(this, peer) ? "OK" : "UNSAVED";
                    sendResult(status);
                    peer.sendResult(status);
                    return false;
                }
                peer.out.println(parts[0] + " " + score);
                return true;
            }
        }

        // 每个接收方都先看到本人的分数，再看到对手的分数。
        private void sendResult(String status) {
            out.println("END " + score + " " + peer.score + " " + status);
        }

        void leave() {
            synchronized (waiting) {
                waiting.remove(mode, this);
                if (!ended && peer != null) {
                    ended = peer.ended = true;
                    peer.out.println("LEFT");
                }
            }
        }
    }

    private static void serve(Socket socket) {
        Player player = null;
        try (socket;
             var in = new BufferedReader(new InputStreamReader(socket.getInputStream(), UTF_8));
             var out = new PrintWriter(socket.getOutputStream(), true, UTF_8)) {
            socket.setSoTimeout(15000);
            String first = in.readLine();
            if (first == null) return;
            String[] args = first.split(" ", 3);
            if (args.length < 2 || !MODES.contains(args[1])) return;
            if (args[0].equals("RANK")) {
                out.println(ranks(args[1]));
                return;
            }
            if (!args[0].equals("JOIN") || args.length != 3 ||
                    !args[2].matches("[^\\p{Cntrl}]{1,12}")) return;
            player = new Player(args[1], args[2], out);
            player.join();
            for (String line; (line = in.readLine()) != null;) {
                if (line.equals("PING")) out.println("PONG");
                else if (!player.update(line)) break;
            }
        } catch (IOException | NumberFormatException ex) {
            System.err.println(ex.getMessage());
        } finally {
            if (player != null) player.leave();
        }
    }

    public static void main(String[] args) throws IOException {
        if (Files.exists(DATA)) {
            try (var rows = Files.lines(DATA, UTF_8)) {
                rows.forEach(line -> {
                    String[] fields = line.split("\t");
                    if (fields.length == 3 && MODES.contains(fields[0]) && fields[2].matches("[0-9]{1,9}"))
                        add(fields[0], fields[1], Integer.parseInt(fields[2]));
                });
            }
        }
        String host = args.length == 0 ? "127.0.0.1" : args[0];
        try (var pool = Executors.newVirtualThreadPerTaskExecutor();
             var server = new ServerSocket(PORT, 32, InetAddress.getByName(host))) {
            System.out.println("Listening on " + server.getLocalSocketAddress());
            while (true) {
                Socket socket = server.accept();
                pool.submit(() -> serve(socket));
            }
        }
    }
}
