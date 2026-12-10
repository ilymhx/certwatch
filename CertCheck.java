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


public class CertCheck {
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
       return "INVALID " + host + " -> expired or not trusted";
    }catch (Exception e) { 
       return "ERROR   " + host + " -> " + e.getMessage();
    }

}


static List<String> loadHosts(String file) throws IOException {
    List<String> hosts = new ArrayList<>();

    for (String line : Files.readAllLines(Path.of(file))){
        String trimmed = line.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("#")){
            continue;
        }
        hosts.add(trimmed);
      }
    return hosts;
}

public static void main(String[] args) throws Exception {
    String file = args.length > 0 ? args[0] : "hosts.txt";
    List<String> hosts = loadHosts(file);

    int port = 443;
    int warnDays = 14;

    long start = System.currentTimeMillis();

    ExecutorService pool = Executors.newFixedThreadPool(10);
    List<Future<String>> futures = new ArrayList<>();

    for (String host : hosts) {
        futures.add(pool.submit(() -> checkHost(host, port, warnDays)));
    }

    for (Future<String> f : futures) {
        System.out.println(f.get());
    }

    pool.shutdown();
    System.out.println("Total: " + (System.currentTimeMillis() - start) + " ms");
  }
}
