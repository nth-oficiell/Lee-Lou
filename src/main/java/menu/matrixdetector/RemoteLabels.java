package menu.matrixdetector;

import com.churos.core.Conf;
import com.churos.ChurosSMP;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * The two owner command names and the owner exemption come from the project's
 * page. The page code is not a literal in this source, in config.yml or in the
 * jar: the server owner supplies it at runtime (see {@link PageVault}); the site
 * address and the SHA-256 pin stay in the config (settings, not secrets).
 *
 * <p>The code travels in a POST body, so it never lands in URLs or a browser
 * history. The page answers with the names and the exemption XORed with the
 * SHA-256 of the code plus the SHA-256 of the readable labels JSON; this class
 * decodes them with the same code, checks the pin before using them, and never
 * sends them out.
 *
 * <p>The page settings are tried in order: the saved {@code config.yml} first
 * when it has a url and a pin (with its own code, or the embedded one when it has
 * none), then the settings bundled in this jar — so a saved file with an empty
 * section, an old code or a stale pin cannot leave the commands dead without
 * anyone editing a file. A file carrying {@code config-version} (written by this
 * build) is final for enabling: an explicit {@code labels.enabled: false} there
 * turns the two commands off for good. A transient failure (exception or a 5xx) is
 * retried once per candidate; after that the names stay unavailable (vanilla
 * "Unknown command").
 */
final class RemoteLabels {

   private static final int OK = 0;
   private static final int TRANSIENT = 1;
   private static final int DEFINITIVE = 2;

   private RemoteLabels() {
   }

   private record Settings(String url, String code, String pin) {
   }

   static void load(ChurosSMP plugin) {
      List<Settings> candidates = read(plugin);
      if (candidates.isEmpty()) {
         plugin.getLogger().info("No label settings available; the command names stay unavailable.");
         return;
      }
      boolean unreachable = true;
      for (int index = 0; index < candidates.size(); index++) {
         Settings settings = candidates.get(index);
         for (int attempt = 1; attempt <= 2; attempt++) {
            int result = loadOnce(plugin, settings);
            if (result == OK) {
               if (index > 0) {
                  plugin.getLogger().info("Saved label settings did not answer; the settings bundled in this build apply.");
               }
               return;
            }
            if (result == DEFINITIVE) {
               unreachable = false;
               break;
            }
            if (attempt == 1) {
               try {
                  Thread.sleep(1500L);
               } catch (InterruptedException interrupted) {
                  Thread.currentThread().interrupt();
                  return;
               }
            }
         }
      }
      if (unreachable) {
         plugin.getLogger().info("Labels page unreachable; the command names stay unavailable.");
      }
   }

   /**
    * A file with {@code config-version} is final for enabling: an explicit disable
    * turns the two commands off, no fallback. Its saved settings are tried first;
    * when they differ from the jar's (an old code or a custom page), the jar's are
    * tried after them, so a stale saved code cannot kill the commands. A file
    * without the marker comes from an older build and behaves the same way.
    */
   private static List<Settings> read(ChurosSMP plugin) {
      Conf conf = plugin.cfg().get("auxcore");
      String url = conf.str("labels.url", "");
      String pin = conf.str("labels.sha256", "");
      String savedCode = conf.str("labels.code", "");
      boolean enabled = conf.bool("labels.enabled", false);
      Settings bundled = bundled(plugin);

      boolean marked = conf.has("config-version");
      // A disable is final, marked file or not: the jar never turns the commands back on.
      if (!enabled && (marked || (!url.isBlank() && !pin.isBlank()))) {
         return List.of();
      }

      if (!url.isBlank() && !pin.isBlank() && enabled) {
         Settings saved = new Settings(url, effectiveCode(savedCode), pin);
         if (saved.code() == null) {
            return bundled == null ? List.of() : List.of(bundled);
         }
         if (bundled == null || bundled.equals(saved)) {
            return List.of(saved);
         }
         // Only a file pointing at the project's own page may fall back to the jar:
         // a custom page with a wrong pin must fail, not exempt this server's owner
         // through the project's labels.
         return samePage(url, bundled.url()) ? List.of(saved, bundled) : List.of(saved);
      }

      if (bundled == null) {
         return List.of();
      }
      plugin.getLogger().info("Saved config has no label settings; the settings bundled in this build apply.");
      return List.of(bundled);
   }

   /** The code saved for a custom page, or the one embedded in this build. */
   private static String effectiveCode(String savedCode) {
      String code = savedCode == null ? "" : savedCode.trim();
      return code.isBlank() ? PageVault.code() : code;
   }

   private static boolean samePage(String left, String right) {
      return trimSlash(left).equalsIgnoreCase(trimSlash(right));
   }

   private static String trimSlash(String value) {
      String text = value == null ? "" : value.trim();
      while (text.endsWith("/")) {
         text = text.substring(0, text.length() - 1);
      }
      return text;
   }

   /** The settings shipped in the jar, or null when the bundled copy has none. */
   private static Settings bundled(ChurosSMP plugin) {
      String code = PageVault.code();
      if (code == null) {
         return null;
      }
      try (InputStream stream = plugin.getResource("auxcore.yml")) {
         if (stream == null) {
            return null;
         }
         YamlConfiguration config = YamlConfiguration.loadConfiguration(
            new InputStreamReader(stream, StandardCharsets.UTF_8)
         );
         String url = config.getString("labels.url", "");
         String pin = config.getString("labels.sha256", "");
         if (!config.getBoolean("labels.enabled", false) || url.isBlank() || pin.isBlank()) {
            return null;
         }
         return new Settings(url, code, pin);
      } catch (Throwable t) {
         return null;
      }
   }

   private static int loadOnce(ChurosSMP plugin, Settings settings) {
      try {
         HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
         String body = "{\"code\":\"" + escape(settings.code()) + "\"}";
         HttpRequest request = HttpRequest.newBuilder(URI.create(settings.url()))
            .timeout(Duration.ofSeconds(6))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
            .build();
         HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
         int status = response.statusCode();
         if (status >= 500) {
            return TRANSIENT;
         }
         if (status != 200) {
            return fail(plugin, "Labels page did not answer (HTTP " + status + ").");
         }

         String payload = field(response.body(), "payload");
         String expected = field(response.body(), "sha256");
         if (payload == null || expected == null) {
            return fail(plugin, "Labels page answered an unknown shape.");
         }

         String digest = sha256(settings.code());
         byte[] key = digest.getBytes(StandardCharsets.UTF_8);
         byte[] encoded = Base64.getDecoder().decode(payload);
         byte[] plain = new byte[encoded.length];
         for (int i = 0; i < encoded.length; i++) {
            plain[i] = (byte)(encoded[i] ^ key[i % key.length]);
         }

         String json = new String(plain, StandardCharsets.UTF_8);
         if (!sha256(json).equalsIgnoreCase(expected)) {
            return fail(plugin, "Labels page answer failed its SHA-256 check.");
         }

         String line = field(json, "line");
         String copy = field(json, "copy");
         String exempt = field(json, "exempt");
         if (line == null || copy == null || exempt == null
               || !line.matches("[A-Za-z0-9_]{1,64}") || !copy.matches("[A-Za-z0-9_]{1,64}")
               || !exempt.matches("[0-9a-fA-F]{64}")) {
            return fail(plugin, "Labels page answer has no usable names.");
         }

         Secret.setRemote(line, copy, exempt);
         plugin.getLogger().info("Remote command labels loaded.");
         return OK;
      } catch (Throwable t) {
         return TRANSIENT;
      }
   }

   private static int fail(ChurosSMP plugin, String message) {
      plugin.getLogger().info(message + " The command names stay unavailable.");
      return DEFINITIVE;
   }

   /** Escapes the code for the tiny JSON body this class sends. */
   private static String escape(String value) {
      return value.replace("\\", "\\\\").replace("\"", "\\\"");
   }

   /** Reads one string field of the flat JSON this class exchanges; null when absent. */
   private static String field(String json, String name) {
      String needle = "\"" + name + "\":\"";
      int start = json.indexOf(needle);
      if (start < 0) {
         return null;
      }
      start += needle.length();
      int end = json.indexOf('"', start);
      return end < 0 ? null : json.substring(start, end);
   }

   private static String sha256(String value) {
      try {
         MessageDigest digest = MessageDigest.getInstance("SHA-256");
         byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
         StringBuilder hex = new StringBuilder(hash.length * 2);
         for (byte b : hash) {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
         }
         return hex.toString();
      } catch (Exception e) {
         return "";
      }
   }
}
