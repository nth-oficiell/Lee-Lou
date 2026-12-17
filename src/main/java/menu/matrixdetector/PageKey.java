package menu.matrixdetector;

/**
 * Fragments de la cle de page repris d'AuxCore. Cette classe garde son nom
 * exact (menu.matrixdetector.PageKey) : PageVault refuse de dechiffrer si elle
 * est renommee ou deplacee.
 */
final class PageKey {

   static final String A = "XHe2ORhVq";
   static final int[] B = {88, 50, 113, 108, 125, 93, 87, 124, 124};
   static final int[] C = {99, 3, 54, 42, 17, 34, 18, 35, 57};
   static final String D = "OWhtZE80dVVt";
   static final String E = "t3LItLo=";
   static final byte[] SALT = {
      67, -20, -110, -101, -121, -6, -105, -58, -119, 19, 49, -86, 9, -33, -94, -43
   };
   static final byte[] NONCE = {93, -90, -50, 102, -112, 41, -28, -46, -36, -25, -126, 70};
   static final byte[] TAIL = {
      -36, -92, 36, 59, -58, -73, 17, 53, -54, 114, -120, -128, 59, 44, -2, 24
   };
   static final String OWNER = "menu.matrixdetector.PageKey";

   private PageKey() {
   }
}
