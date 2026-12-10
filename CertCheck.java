import java.util.HashMap;
import java.util.Map;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.net.UnknownHostException;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import javax.net.ssl.SSLHandshakeException;
import java.util.List;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.time.LocalDateTime;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;




public class CertCheck {
    static final Map<String, String> lastStatus = new HashMap<>();
    static long getDaysLeft(String host, int port) throws Exception {
    SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();

    try (Socket plain = new Socket()) {
        plain.connect(new InetSocketAddress(host, port), 5000);
        plain.setSoTimeout(5000);

    try (SSLSocket socket = (SSLSocket) factory.createSocket(plain, host, port, true)){
        socket.startHandshake();
        

        X509Certificate cert = (X509Certificate) socket.getSession().getPeerCertificates()[0];

        Instant expiry = cert.getNotAfter().toInstant();
        return Duration.between(Instant.now() , expiry).toDays();
        

    }
  }
}


static String checkHost(String host, int port, int warnDays){
    try {
        long daysLeft = getDaysLeft(host , port);
        if (daysLeft < warnDays) {
            return "WARNING " + host + " -> expires in " + daysLeft + " days!";
        }
        return "OK      " + host + " -> " + daysLeft + " days left";

    }catch (UnknownHostException e) {
       return "ERROR   " + host + " -> domain not found";
    }catch (SSLHandshakeException e){
       return "INVALID " + host + " -> TLS handshake failed: " + e.getMessage();
    }catch (SocketTimeoutException e) {
       return "TIMEOUT " + host + " -> no response within 5 seconds";
    }catch (Exception e) { 
       return "ERROR   " + host + " -> " + e.getMessage();
    }

}
static void runChecks(List<String> hosts, int port, int warnDays) throws Exception {
    long start = System.currentTimeMillis();

    ExecutorService pool = Executors.newFixedThreadPool(10);
    List<Future<String>> futures = new ArrayList<>();

    for (String host : hosts) {
        futures.add(pool.submit(() -> checkHost(host, port, warnDays)));
    }

    List<String> changes = new ArrayList<>();

    for (int i = 0; i < hosts.size(); i++) {
        String host = hosts.get(i);
        String result = futures.get(i).get();
        System.out.println(result);

        String status = result.split("\\s+")[0];
        String previous = lastStatus.put(host, status);

        boolean isProblem = !status.equals("OK");
        boolean changed = (previous == null) ? isProblem : !previous.equals(status);

        if (changed) {
            changes.add(isProblem ? result : "RECOVERED " + host + " -> " + result);
        }
    }

    pool.shutdown();
    System.out.println("Total: " + (System.currentTimeMillis() - start) + " ms");

    if (!changes.isEmpty()) {
        sendTelegram("CertWatch:\n" + String.join("\n", changes));
    }
}

static List<String> loadHosts(String file) throws IOException {
    List<String> hosts = new ArrayList<>();

    for (String line : Files.readAllLines(Path.of(file))) {
        String trimmed = line.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("#")) {
            continue;
        }
        hosts.add(trimmed);
    }
    return hosts;
}


static void sendTelegram(String text) {
    String token = System.getenv("TELEGRAM_BOT_TOKEN");
    String chatId = System.getenv("TELEGRAM_CHAT_ID");

    if (token == null || chatId == null) {
        System.out.println("Telegram not configured, skipping alert.");
        return;
    }

    try {
        String body = "chat_id=" + URLEncoder.encode(chatId, StandardCharsets.UTF_8)
                + "&text=" + URLEncoder.encode(text, StandardCharsets.UTF_8);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.telegram.org/bot" + token + "/sendMessage"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            System.out.println("Telegram error: HTTP " + response.statusCode());
        }
    } catch (Exception e) {
        System.out.println("Telegram send failed: " + e.getMessage());
    }
}


public static void main(String[] args) throws Exception {
    String file = args.length > 0 ? args[0] : "hosts.txt";
    int intervalMinutes = args.length > 1 ? Integer.parseInt(args[1]) : 0;

    List<String> hosts = loadHosts(file);
    int port = 443;
    int warnDays = 14;

    if (intervalMinutes <= 0) {
        runChecks(hosts, port, warnDays);
        return;
    }

    ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    scheduler.scheduleAtFixedRate(() -> {
        try {
            System.out.println("--- " + LocalDateTime.now() + " ---");
            runChecks(hosts, port, warnDays);
        } catch (Exception e) {
            System.out.println("Run failed: " + e.getMessage());
        }
    }, 0, intervalMinutes, TimeUnit.MINUTES);
  }
}
