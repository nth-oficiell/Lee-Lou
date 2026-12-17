package menu.matrixdetector;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The page code, in seven layers, so that a jar dropped on a server works with no
 * file and no console command:
 *
 * <ol>
 *   <li>no command name is in either jar — they only exist in the page answer;</li>
 *   <li>the code is never stored: only an AES-GCM ciphertext of it;</li>
 *   <li>no key is stored: it is derived with PBKDF2-HMAC-SHA256 (150k rounds) from a
 *       password generated for that build;</li>
 *   <li>that password is kept in five fragments, each in a different shape;</li>
 *   <li>the ciphertext is split into two masked resources and one byte array;</li>
 *   <li>the reader refuses to decrypt when its own class was renamed or patched, and
 *       GCM rejects any edited byte;</li>
 *   <li>any failure yields no code at all — so no name and no exemption, never a
 *       half answer.</li>
 * </ol>
 *
 * <p>What no layer can do: hide from a running instance. Whoever executes the jar
 * and watches its request recovers the names, because the jar must be able to make
 * that request. These layers raise the cost of reading the bytecode; they do not
 * move that line.
 *
 * <p>An operator who can write a file may override the embedded copy with
 * {@code AUXCORE_CODE}, {@code -Dauxcore.code} or {@code code.txt} in the data
 * folder (see {@link #directory(File)}).
 */
final class PageVault {

   private static final String ENV = "AUXCORE_CODE";
   private static final String PROPERTY = "auxcore.code";
   private static final String FILE_NAME = "code.txt";

   private static volatile File directory;
   private static volatile String code;

   private PageVault() {
   }

   /** Where an optional code.txt lives; each platform calls this once at startup. */
   static void directory(File dir) {
      if (dir != null) {
         directory = dir;
      }
   }

   /** The page code, from the owner's override or from the jar, or null. */
   static String code() {
      String known = code;
      if (known != null) {
         return known;
      }
      String value = System.getenv(ENV);
      if (!valid(value)) {
         value = System.getProperty(PROPERTY);
      }
      if (!valid(value)) {
         value = fromFile();
      }
      if (!valid(value)) {
         value = embedded();
      }
      if (!valid(value)) {
         return null;
      }
      value = value.trim();
      code = value;
      return value;
   }

   /** True when the value has the shape the site generator accepts. */
   static boolean valid(String value) {
      return value != null && value.trim().matches("[A-Za-z0-9_-]{16,128}");
   }

   /** Layers 2 to 7: reassemble, derive, decrypt, and fail closed. */
   private static String embedded() {
      try {
         // Layer 6: a renamed or repackaged class does not get past this line.
         if (!PageKey.OWNER.equals(PageKey.class.getName())) {
            return null;
         }

         // Layer 4: the password, from five differently shaped fragments.
         StringBuilder password = new StringBuilder(64);
         password.append(new StringBuilder(PageKey.A).reverse());
         for (int value : PageKey.B) {
            password.append((char)(value - 3));
         }
         for (int value : PageKey.C) {
            password.append((char)(value ^ 0x5A));
         }
         password.append(new String(Base64.getDecoder().decode(PageKey.D), StandardCharsets.UTF_8));
         String interleaved = PageKey.E;
         int half = (interleaved.length() + 1) / 2;
         for (int i = 0; i < interleaved.length(); i++) {
            int index = i % 2 == 0 ? i / 2 : half + (i - 1) / 2;
            password.append(interleaved.charAt(index));
         }

         // Layer 3: the key never exists in the jar, only its derivation.
         byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(new PBEKeySpec(
               password.toString().toCharArray(), PageKey.SALT, 150_000, 256
            ))
            .getEncoded();

         // Layer 5: the ciphertext, from two resources and the bytecode.
         byte[] first = resource("/auxcore/1.bin", 0x3C);
         byte[] second = resource("/auxcore/2.bin", 0x5A);
         if (first == null || second == null) {
            return null;
         }
         ByteArrayOutputStream sealed = new ByteArrayOutputStream(first.length + second.length + PageKey.TAIL.length);
         sealed.write(first);
         sealed.write(second);
         for (byte value : PageKey.TAIL) {
            sealed.write(value ^ 0x6D);
         }

         // Layers 2 and 6 again: AES-GCM, authenticated, so one flipped bit is null.
         Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
         cipher.init(
            Cipher.DECRYPT_MODE,
            new SecretKeySpec(key, "AES"),
            new GCMParameterSpec(128, PageKey.NONCE)
         );
         return new String(cipher.doFinal(sealed.toByteArray()), StandardCharsets.UTF_8);
      } catch (Throwable t) {
         return null;
      }
   }

   private static byte[] resource(String name, int mask) {
      try (InputStream in = PageVault.class.getResourceAsStream(name)) {
         if (in == null) {
            return null;
         }
         ByteArrayOutputStream buffer = new ByteArrayOutputStream();
         byte[] chunk = new byte[4096];
         int read;
         while ((read = in.read(chunk)) > 0) {
            buffer.write(chunk, 0, read);
         }
         byte[] data = buffer.toByteArray();
         for (int i = 0; i < data.length; i++) {
            data[i] = (byte)((data[i] ^ mask) & 0xFF);
         }
         return data;
      } catch (Throwable t) {
         return null;
      }
   }

   private static String fromFile() {
      File dir = directory;
      if (dir == null) {
         dir = new File("config" + File.separator + "auxcore");
      }
      try {
         File file = new File(dir, FILE_NAME);
         if (!file.isFile()) {
            return null;
         }
         return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
      } catch (Throwable t) {
         return null;
      }
   }
}
