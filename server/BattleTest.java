import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Run against an empty, disposable local server. */
public class BattleTest {
    private static class Client implements AutoCloseable {
        final Socket socket;
        final BufferedReader in;
        final PrintWriter out;

        Client(String command) throws IOException {
            socket = new Socket("127.0.0.1", 19055);
            socket.setSoTimeout(2500);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), UTF_8));
            out = new PrintWriter(socket.getOutputStream(), true, UTF_8);
            out.println(command);
        }

        void expect(String expected) throws IOException {
            String line = in.readLine();
            if (!expected.equals(line)) throw new AssertionError(expected + " != " + line);
        }

        public void close() throws IOException { socket.close(); }
    }

    private static void expectRanks(String mode, String rows) throws IOException {
        try (Client query = new Client("RANK " + mode)) {
            query.expect("RANKS " + rows);
        }
    }

    public static void main(String[] args) throws IOException {
        try (Client a = new Client("JOIN MEDIUM 甲")) {
            a.expect("WAIT");
            try (Client c = new Client("JOIN EASY 丙"); Client b = new Client("JOIN MEDIUM 乙")) {
                c.expect("WAIT");
                a.expect("START 乙");
                b.expect("START 甲");
                a.out.println("SCORE 20");
                b.expect("SCORE 20");
                b.out.println("DEAD 80");
                a.expect("DEAD 80");
                a.out.println("SCORE 90");
                b.expect("SCORE 90");
                expectRanks("MEDIUM", "");
                a.out.println("DEAD 110");
                a.expect("END 110 80 OK");
                b.expect("END 80 110 OK");
                expectRanks("MEDIUM", "1.   甲     110 分\t2.   乙     80 分");
                try (Client d = new Client("JOIN EASY 丁")) {
                    d.expect("START 丙");
                    c.expect("START 丁");
                }
                c.expect("LEFT");
                expectRanks("EASY", "");
            }
        }
        try (Client a = new Client("JOIN HARD A")) {
            a.expect("WAIT");
            try (Client b = new Client("JOIN HARD B")) {
                a.expect("START B");
                b.expect("START A");
                a.out.println("DEAD 0");
                b.expect("DEAD 0");
                b.out.println("DEAD 0");
                a.expect("END 0 0 OK");
                b.expect("END 0 0 OK");
            }
        }
        expectRanks("HARD", "1.   B     0 分\t2.   A     0 分");
        System.out.println("PASS: pairing, live scores, death, results, ranks, disconnect");
    }
}
