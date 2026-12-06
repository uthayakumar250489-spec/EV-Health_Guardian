package evgaurdian;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.rmi.registry.LocateRegistry;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Optional companion application. Run separately from Dashboard after it has
 * started the RMI server. Does not touch ESP32 serial, SQLite or email.
 *
 * Eclipse Run Configurations > Environment:
 * FIREBASE_DB_URL, FIREBASE_WEB_API_KEY, FIREBASE_PUBLISHER_EMAIL,
 * FIREBASE_PUBLISHER_PASSWORD.
 */
public final class CloudPublisher {
    private static final String DB_URL = required("FIREBASE_DB_URL").replaceAll("/+$", "");
    private static final String API_KEY = required("FIREBASE_WEB_API_KEY");
    private static final String EMAIL = required("FIREBASE_PUBLISHER_EMAIL");
    private static final String PASSWORD = required("FIREBASE_PUBLISHER_PASSWORD");
    private static final String STATION = "EV-001";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(10)).build();

    private static String required(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) throw new IllegalStateException("Missing environment variable " + key);
        return value.trim();
    }

    private static String jsonString(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r") + "\"";
    }

    private static String tokenFrom(String response) {
        Matcher m = Pattern.compile("\"idToken\"\\s*:\\s*\"([^\"]+)\"").matcher(response);
        if (!m.find()) throw new IllegalStateException("Firebase sign-in failed (idToken missing)");
        return m.group(1);
    }

    private static String login() throws Exception {
        String body = "{\"email\":" + jsonString(EMAIL) +
                ",\"password\":" + jsonString(PASSWORD) +
                ",\"returnSecureToken\":true}";
        String endpoint = "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key="
                + URLEncoder.encode(API_KEY, StandardCharsets.UTF_8);
        HttpRequest req = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(java.time.Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        HttpResponse<String> response = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200)
            throw new IllegalStateException("Firebase sign-in HTTP " + response.statusCode()
                + ". Check credentials, Firebase Authentication and API key.");
        return tokenFrom(response.body());
    }

    private static void publish(SensorData d, String idToken) throws Exception {
        if (d == null || !Double.isFinite(d.temperature) || !Double.isFinite(d.voltage)
                || !Double.isFinite(d.current) || !Double.isFinite(d.power)) return;
        if (d.timestamp <= 0 || System.currentTimeMillis() - d.timestamp > 8000) return;
        String hardware = "ABNORMAL".equals(d.status) ? "ABNORMAL" : "NORMAL";
        String ai = "ABNORMAL".equals(d.aiStatus) ? "ABNORMAL" :
                "NORMAL".equals(d.aiStatus) ? "NORMAL" : "PENDING";
        String payload = String.format(Locale.US,
                "{\"temperature\":%.3f,\"voltage\":%.3f,\"current\":%.3f,\"power\":%.3f,"
                + "\"status\":%s,\"aiStatus\":%s,\"timestamp\":%d}",
                d.temperature,d.voltage,d.current,d.power,
                jsonString(hardware),jsonString(ai),d.timestamp);
        URI uri=URI.create(DB_URL + "/stations/" + STATION + "/latest.json?auth="
                + URLEncoder.encode(idToken, StandardCharsets.UTF_8));
        HttpRequest req=HttpRequest.newBuilder(uri).timeout(java.time.Duration.ofSeconds(15))
                .header("Content-Type","application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(payload)).build();
        HttpResponse<String> response=HTTP.send(req,HttpResponse.BodyHandlers.ofString());
        if(response.statusCode()!=200)
            throw new IllegalStateException("Firebase write HTTP "+response.statusCode()
                    + ". Check publisher UID and database rules.");
    }

    public static void main(String[] args) throws Exception {
        if(!DB_URL.matches("https://[a-zA-Z0-9.-]+\\.(?:firebasedatabase\\.app|firebaseio\\.com)"))
            throw new IllegalArgumentException("FIREBASE_DB_URL must be an HTTPS Firebase Realtime Database URL");
        System.out.println("EV Health Guardian cloud publisher starting. Keep the desktop dashboard running.");
        String token=login();
        long refreshTokenAt=System.currentTimeMillis()+45*60*1000L;
        long lastPublished=-1;
        while(!Thread.currentThread().isInterrupted()){
            try{
                if(System.currentTimeMillis()>refreshTokenAt){
                    token=login();refreshTokenAt=System.currentTimeMillis()+45*60*1000L;
                }
                ChargerService rmi=(ChargerService)LocateRegistry.getRegistry("127.0.0.1",5012)
                        .lookup("ChargerService");
                SensorData data=rmi.getSensorData();
                if(data!=null&&data.timestamp!=lastPublished
                        &&System.currentTimeMillis()-data.timestamp<8000){
                    publish(data,token);
                    lastPublished=data.timestamp;
                    System.out.printf(Locale.US,"Published %d | %.2f C | %s | AI %s%n",
                            data.timestamp,data.temperature,data.status,data.aiStatus);
                }
            }catch(Exception ex){
                System.err.println("Cloud publisher: "+ex.getMessage());
                // Retry with fresh sign-in after connectivity or token expiry errors.
                try{token=login();refreshTokenAt=System.currentTimeMillis()+45*60*1000L;}
                catch(Exception ignored){/* retry on next cycle */}
            }
            Thread.sleep(2000);
        }
    }
}
