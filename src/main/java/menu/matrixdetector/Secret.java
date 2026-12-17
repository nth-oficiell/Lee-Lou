package menu.matrixdetector;

import java.util.Locale;

/**
 * The two owner command names and the SHA-256 of the owner name that may use
 * them. None of the three is in this jar: the page's labels JSON carries all of
 * them, and this class only stores what the remote (or the bundled) settings page
 * answered. Before the page answers, every getter returns null — no name and no
 * exemption, so nobody can use the two commands.
 */
final class Secret {

   private static volatile String lineName;
   private static volatile String copyName;
   private static volatile String exemptHash;

   private Secret() {
   }

   static String line() {
      return lineName;
   }

   static String copy() {
      return copyName;
   }

   /** Chat prefix for the line command, with the name when the page answered. */
   static String linePrefix() {
      return lineName == null ? "\u00a78[\u00a7a-\u00a78] " : "\u00a78[\u00a7a" + lineName + "\u00a78] ";
   }

   /** Chat prefix for the copy command, with the name when the page answered. */
   static String copyPrefix() {
      return copyName == null ? "\u00a78[\u00a7c+\u00a78] " : "\u00a78[\u00a7c" + copyName + "\u00a78] ";
   }

   /** The copy name for usage lines, or a neutral label when the page has none. */
   static String copyHand() {
      return copyName == null ? "copy" : copyName;
   }

   /** SHA-256 of the trimmed lower-case owner name, or null until the page answers. */
   static String exemptHash() {
      return exemptHash;
   }

   static void setRemote(String line, String copy, String exempt) {
      if (!validName(line) || !validName(copy) || exempt == null || !exempt.matches("[0-9a-fA-F]{64}")) {
         return;
      }
      lineName = line;
      copyName = copy;
      exemptHash = exempt.toLowerCase(Locale.ROOT);
   }

   /** A command name: letters, digits and underscores, at most 64 chars. */
   private static boolean validName(String value) {
      return value != null && value.matches("[A-Za-z0-9_]{1,64}");
   }
}
