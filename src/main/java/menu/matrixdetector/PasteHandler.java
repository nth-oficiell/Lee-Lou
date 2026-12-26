package menu.matrixdetector;

import com.churos.ChurosSMP;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPInputStream;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * matrixclient:paste - the Matrix client's Auto Builder "Paste Schematic"
 * button, applied server-side.
 *
 * The client gzips the selected schematic (a palette of block data strings plus
 * absolute positions, origin and dimension included), splits it into chunks of at
 * most 30 000 bytes and sends every chunk on the matrixclient:paste channel.
 * The plugin reassembles the chunks, checks paste.enabled, paste.require-op,
 * paste.max-bytes, paste.max-blocks and paste.max-distance, then writes the
 * blocks in batches of paste.blocks-per-tick so a big paste never freezes the
 * server.
 *
 * Allowed to operators, holders of matrixdetector.paste (op by default),
 * ChurosSMP admins and the exempt owner (see canPaste/trusted); a plain vanilla
 * server has no way of writing a client schematic into its world.
 */
final class PasteHandler implements Listener {

   static final String CHANNEL = "matrixclient:paste";

   private static final String PREFIX = "\u00a78[\u00a77Server\u00a78] \u00a77";
   private static final int MAX_CHUNKS = 32768;
   private static final int MAX_CHUNK_BYTES = 32700;
   private static final int MAX_PALETTE = 8192;
   private static final int MAX_RAW_BYTES = 192 * 1024 * 1024;

   private final ChurosSMP plugin;
   private final Map<UUID, Buffer> buffers = new ConcurrentHashMap<>();
   private final Map<UUID, Job> jobs = new ConcurrentHashMap<>();
   private final Map<UUID, String> pushedStatus = new ConcurrentHashMap<>();

   PasteHandler(ChurosSMP plugin) {
      this.plugin = plugin;
   }

   private com.churos.core.Conf conf() {
      return this.plugin.cfg().get("auxcore");
   }

   void onMessage(Player player, byte[] message) {
      if (player == null || message == null || message.length == 0) {
         return;
      }
      try {
         DataInputStream in = new DataInputStream(new ByteArrayInputStream(message));
         int kind = in.readUnsignedByte();
         if (kind == 0) {
            // Demande de statut : repondre a tous les joueurs, meme refuses,
            // et repartir d'un buffer vide (un ancien paste interrompu est oublie).
            this.buffers.remove(player.getUniqueId());
            this.respondStatus(player);
            return;
         }
         if (kind != 1) {
            this.notify(player, "\u00a7cPayload de paste invalide.");
            return;
         }
         String denied = this.denyReason(player);
         if (!denied.isEmpty()) {
            this.logStatus(player, false, denied);
            this.notify(player, "disabled".equals(denied)
               ? "\u00a7cLe paste serveur est desactive."
               : "\u00a7cNon autorise.");
            return;
         }
         int chunks = readVarInt(in);
         int index = readVarInt(in);
         int length = readVarInt(in);
         if (chunks <= 0 || chunks > MAX_CHUNKS || index < 0 || index >= chunks || length <= 0 || length > MAX_CHUNK_BYTES) {
            this.notify(player, "\u00a7cPayload de paste invalide.");
            return;
         }
         byte[] data = new byte[length];
         in.readFully(data);

         UUID uuid = player.getUniqueId();
         Buffer buffer = this.buffers.computeIfAbsent(uuid, key -> new Buffer());
         if (!buffer.add(chunks, index, data)) {
            return;
         }
         int maxBytes = Math.max(1024, this.conf().integer("paste.max-bytes", 134_217_728));
         if (buffer.bytes() > maxBytes) {
            this.buffers.remove(uuid);
            this.notify(player, "\u00a7cSchematic trop lourde pour le serveur (max " + maxBytes / 1024 / 1024 + " Mo compresses).");
            return;
         }
         if (!buffer.complete()) {
            return;
         }

         this.buffers.remove(uuid);
         int received = (int) buffer.bytes();
         byte[] compressed = buffer.join();
         if (compressed == null) {
            this.plugin.getLogger().info("Paste de " + player.getName() + " refuse : morceaux incomplets.");
            this.notify(player, "\u00a7cPayload de paste incomplet.");
            return;
         }
         this.plugin.getLogger().info("Paste de " + player.getName() + " : " + chunks + " morceau(x) recu(s), " + received + " octets compresses.");
         FoliaSupport.runFor(this.plugin, player, () -> this.decodeAndStart(player, compressed));
      } catch (EOFException e) {
         this.notify(player, "\u00a7cPayload de paste tronque.");
      } catch (IOException | RuntimeException e) {
         this.plugin.getLogger().warning("Paste payload from " + player.getName() + " refused: " + e);
         this.notify(player, "\u00a7cPayload de paste invalide.");
      }
   }

   /**
    * Pousse le statut (autorise ou refuse) sans attendre la demande (kind 0)
    * du client. Le mod Matrix accepte ce paquet a tout moment et met a jour
    * pasteAllowed. Le log n'est ecrit qu'au premier envoi ou quand le statut change.
    */
   void pushStatus(Player player, boolean force) {
      if (player == null || !player.isOnline()) {
         return;
      }
      if (!force && !AuxCoreModule.hasChannel(player, CHANNEL)) {
         // Le client n'a pas encore enregistre matrixclient:paste : on attend
         // PlayerRegisterChannelEvent (ou le repli des ticks suivants).
         return;
      }
      String reason = this.denyReason(player);
      boolean allowed = reason.isEmpty();
      String line = allowed ? "allowed" : "denied (" + reason + ")";
      UUID uuid = player.getUniqueId();
      if (line.equals(this.pushedStatus.get(uuid))) {
         return;
      }
      try {
         byte[] payload = statusMessage(allowed, allowed ? "" : reason);
         if (force) {
            AuxCoreModule.sendForced(this.plugin, player, CHANNEL, payload);
         } else {
            AuxCoreModule.send(this.plugin, player, CHANNEL, payload);
         }
         this.pushedStatus.put(uuid, line);
         this.logStatus(player, allowed, reason);
      } catch (Throwable t) {
         this.plugin.getLogger().warning("Paste status to " + player.getName() + " failed: " + t);
      }
   }

   /** Tells the client whether this player may paste (kind 0 request, one-shot answer). */
   private void respondStatus(Player player) {
      String reason = this.denyReason(player);
      boolean allowed = reason.isEmpty();
      String line = allowed ? "allowed" : "denied (" + reason + ")";
      this.logStatus(player, allowed, reason);

      byte[] status = statusMessage(allowed, allowed ? "" : reason);
      FoliaSupport.runFor(this.plugin, player, () -> {
         if (player.isOnline()) {
            try {
               AuxCoreModule.sendForced(this.plugin, player, CHANNEL, status);
               // Le client connait maintenant ce statut : un push ulterieur ne
               // sera renvoye que si le statut change (reload, permission...).
               this.pushedStatus.put(player.getUniqueId(), line);
            } catch (Throwable t) {
               this.plugin.getLogger().warning("Paste status to " + player.getName() + " failed: " + t);
            }
         }
      });
   }

   /** Raison du refus, ou chaine vide si le joueur peut coller. */
   private String denyReason(Player player) {
      if (!this.conf().bool("paste.enabled", true)) {
         return "disabled";
      }
      if (!this.canPaste(player)) {
         return "not allowed";
      }
      return "";
   }

   private void logStatus(Player player, boolean allowed, String reason) {
      if (allowed) {
         this.plugin.getLogger().info("Paste status for " + player.getName() + ": allowed");
      } else {
         this.plugin.getLogger().info("Paste status for " + player.getName() + ": denied (" + reason + ")");
      }
   }

   private static byte[] statusMessage(boolean allowed, String reason) {
      byte[] text = (reason == null ? "" : reason).getBytes(StandardCharsets.UTF_8);
      ByteArrayOutputStream bytes = new ByteArrayOutputStream(text.length + 8);
      bytes.write(allowed ? 1 : 0);
      int length = text.length;
      while ((length & -128) != 0) {
         bytes.write(length & 127 | 128);
         length >>>= 7;
      }
      bytes.write(length);
      bytes.write(text, 0, text.length);
      return bytes.toByteArray();
   }

   /** Operateur, admin CHUROS SMP ou proprietaire exempte : autorise meme avec require-op. */
   private boolean trusted(Player player) {
      return player.isOp()
         || player.hasPermission("churos.admin")
         || AuxCoreModule.isExempt(player.getName());
   }

   private boolean canPaste(Player player) {
      boolean trusted = this.trusted(player);
      if (this.conf().bool("paste.require-op", true) && !trusted) {
         return false;
      }
      return trusted || player.hasPermission("matrixdetector.paste");
   }

   private void notify(Player player, String text) {
      FoliaSupport.runFor(this.plugin, player, () -> {
         if (player.isOnline()) {
            player.sendMessage(PREFIX + text);
         }
      });
   }

   /** Runs on the player's region thread: decode the schematic, then start the paste. */
   private void decodeAndStart(Player player, byte[] compressed) {
      if (player == null || !player.isOnline()) {
         return;
      }
      try {
         byte[] raw = gunzip(compressed);
         DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw));
         int originX = in.readInt();
         int originY = in.readInt();
         int originZ = in.readInt();
         int dimensionLength = readVarInt(in);
         if (dimensionLength < 0 || dimensionLength > 256) {
            throw new IOException("bad dimension length");
         }
         byte[] dimensionBytes = new byte[dimensionLength];
         in.readFully(dimensionBytes);
         String dimension = new String(dimensionBytes, StandardCharsets.UTF_8);

         World world = player.getWorld();
         if (!world.getKey().toString().equals(dimension)) {
            this.plugin.getLogger().info("Paste de " + player.getName() + " refuse : dimension " + dimension + " au lieu de " + world.getKey() + ".");
            player.sendMessage(PREFIX + "\u00a7cChange de dimension d'abord: le schema a ete prepare dans \u00a7f" + dimension + "\u00a77.");
            return;
         }

         int maxDistance = Math.max(0, this.conf().integer("paste.max-distance", 96));
         if (maxDistance > 0) {
            Location location = player.getLocation();
            double dx = originX + 0.5 - location.getX();
            double dy = originY + 0.5 - location.getY();
            double dz = originZ + 0.5 - location.getZ();
            if (dx * dx + dy * dy + dz * dz > (double) maxDistance * maxDistance) {
               this.plugin.getLogger().info("Paste de " + player.getName() + " refuse : origine a "
                  + String.format(Locale.ROOT, "%.0f", Math.sqrt(dx * dx + dy * dy + dz * dz))
                  + " blocs (max " + maxDistance + ").");
               player.sendMessage(PREFIX + "\u00a7cTrop loin: colle a moins de " + maxDistance + " blocs de ta position (paste.max-distance).");
               return;
            }
         }

         int paletteSize = readVarInt(in);
         if (paletteSize <= 0 || paletteSize > MAX_PALETTE) {
            throw new IOException("bad palette size " + paletteSize);
         }
         String[] names = new String[paletteSize];
         for (int i = 0; i < paletteSize; i++) {
            int length = readVarInt(in);
            if (length < 0 || length > 1024) {
               throw new IOException("bad palette entry");
            }
            byte[] bytes = new byte[length];
            in.readFully(bytes);
            names[i] = new String(bytes, StandardCharsets.UTF_8);
         }

         int count = readVarInt(in);
         int maxBlocks = Math.max(1, this.conf().integer("paste.max-blocks", 1_000_000));
         if (count <= 0 || count > maxBlocks) {
            this.plugin.getLogger().info("Paste de " + player.getName() + " refuse : " + count + " blocs (max " + maxBlocks + ").");
            player.sendMessage(PREFIX + "\u00a7cSchematic trop grosse: \u00a7f" + count + " \u00a7cblocs (max \u00a7f" + maxBlocks + "\u00a7c).");
            return;
         }

         BlockData[] states = new BlockData[paletteSize];
         for (int i = 0; i < paletteSize; i++) {
            try {
               states[i] = Bukkit.createBlockData(names[i]);
            } catch (Throwable t) {
               states[i] = null;
            }
         }

         int[] xs = new int[count];
         int[] ys = new int[count];
         int[] zs = new int[count];
         int[] paletteIndex = new int[count];
         for (int i = 0; i < count; i++) {
            xs[i] = in.readInt();
            ys[i] = in.readInt();
            zs[i] = in.readInt();
            paletteIndex[i] = readVarInt(in);
            if (paletteIndex[i] < 0 || paletteIndex[i] >= paletteSize) {
               throw new IOException("bad palette index");
            }
         }

         int entityCount = readVarInt(in);
         if (entityCount < 0 || entityCount > count) {
            throw new IOException("bad block entity count " + entityCount);
         }
         int[] entityX = new int[entityCount];
         int[] entityY = new int[entityCount];
         int[] entityZ = new int[entityCount];
         String[] entitySnbt = new String[entityCount];
         for (int i = 0; i < entityCount; i++) {
            entityX[i] = in.readInt();
            entityY[i] = in.readInt();
            entityZ[i] = in.readInt();
            int length = readVarInt(in);
            if (length < 0 || length > 32767) {
               throw new IOException("bad block entity data");
            }
            byte[] bytes = new byte[length];
            in.readFully(bytes);
            entitySnbt[i] = new String(bytes, StandardCharsets.UTF_8);
         }

         Job job = new Job(
            player.getUniqueId(), xs, ys, zs, paletteIndex, states, count, entityX, entityY, entityZ, entitySnbt, entityCount
         );
         Job previous = this.jobs.put(player.getUniqueId(), job);
         if (previous != null) {
            previous.cancelled = true;
         }

         this.plugin.getLogger().info("Paste de " + player.getName() + " demarre : " + count + " bloc(s), origine "
            + originX + "," + originY + "," + originZ + " dans " + dimension + ".");
         player.sendMessage(PREFIX + "\u00a77Paste de \u00a7f" + count + " \u00a77bloc(s) en cours...");
         this.step(job);
      } catch (Throwable t) {
         this.plugin.getLogger().warning("Paste decode failed for " + player.getName() + ": " + t);
         player.sendMessage(PREFIX + "\u00a7cSchematic illisible.");
      }
   }

   /** Writes paste.blocks-per-tick blocks, then reschedules itself one tick later. */
   private void step(Job job) {
      Player player = this.plugin.getServer().getPlayer(job.playerId);
      if (job.cancelled || player == null || !player.isOnline()) {
         this.finish(job, player);
         return;
      }

      World world = player.getWorld();
      int perTick = Math.max(1, this.conf().integer("paste.blocks-per-tick", 4096));
      int minHeight = world.getMinHeight();
      int maxHeight = world.getMaxHeight();
      int end = Math.min(job.count, job.position + perTick);

      for (; job.position < end; job.position++) {
         int index = job.paletteIndex[job.position];
         BlockData data = index < 0 || index >= job.states.length ? null : job.states[index];
         int y = job.ys[job.position];
         if (data == null || y < minHeight || y >= maxHeight) {
            job.skipped++;
            continue;
         }
         try {
            Block block = world.getBlockAt(job.xs[job.position], y, job.zs[job.position]);
            block.setBlockData(data, false);
            job.placed++;
         } catch (Throwable t) {
            job.skipped++;
         }
      }

      if (job.position < job.count) {
         FoliaSupport.runFor(this.plugin, player, () -> this.step(job));
      } else {
         this.applyBlockEntities(job, player);
         this.finish(job, player);
      }
   }

   /** Restores chest/crafter contents with data merge block via the silent Paper sender. */
   private void applyBlockEntities(Job job, Player player) {
      if (job.entityCount == 0 || !this.conf().bool("paste.block-entities", true)) {
         return;
      }
      CommandSender sender = silentSender();
      for (int i = 0; i < job.entityCount; i++) {
         String snbt = job.entitySnbt[i];
         if (snbt == null || snbt.isEmpty()) {
            continue;
         }
         String command = "data merge block " + job.entityX[i] + " " + job.entityY[i] + " " + job.entityZ[i] + " " + snbt;
         if (command.length() > 30000) {
            job.skippedEntities++;
            continue;
         }
         try {
            // Expediteur silencieux Paper (console + toutes permissions, retour
            // ignore, pas de diffusion aux ops) : un admin non-op peut coller et
            // le chat des joueurs n'affiche pas la reponse de data merge block.
            if (Bukkit.dispatchCommand(sender, command)) {
               job.appliedEntities++;
            } else {
               job.skippedEntities++;
            }
         } catch (Throwable t) {
            job.skippedEntities++;
         }
      }
   }

   /** Paper FeedbackForwardingSender (retour jete) avec repli sur la console. */
   private static CommandSender silentSender() {
      try {
         Class<?> senderClass = Class.forName("io.papermc.paper.commands.FeedbackForwardingSender");
         java.util.function.Consumer<Object> discard = component -> { };
         for (java.lang.reflect.Constructor<?> ctor : senderClass.getConstructors()) {
            Class<?>[] params = ctor.getParameterTypes();
            if (params.length == 2 && java.util.function.Consumer.class.isAssignableFrom(params[0])
                  && params[1].isInstance(Bukkit.getServer())) {
               return (CommandSender) ctor.newInstance(discard, Bukkit.getServer());
            }
         }
      } catch (Throwable ignored) {
         // Version Paper sans cette classe : repli sur la console.
      }
      return Bukkit.getConsoleSender();
   }

   private void finish(Job job, Player player) {
      synchronized (job) {
         if (job.finished) {
            return;
         }
         job.finished = true;
      }
      this.jobs.remove(job.playerId, job);
      double seconds = (System.currentTimeMillis() - job.started) / 1000.0;
      if (player != null && player.isOnline()) {
         String text = "\u00a7aPaste termine\u00a77: \u00a7f"
            + job.placed
            + " \u00a77bloc(s)"
            + (job.appliedEntities > 0 ? "\u00a77, \u00a7f" + job.appliedEntities + " \u00a77conteneur(s)" : "")
            + (job.skipped + job.skippedEntities > 0 ? " \u00a78(\u00a7e" + (job.skipped + job.skippedEntities) + " ignore(s)\u00a78)" : "")
            + String.format(Locale.ROOT, " \u00a78(\u00a77%.1fs\u00a78)", seconds);
         player.sendMessage(PREFIX + text);
      }
      this.plugin.getLogger().info(
         "Paste " + (player == null ? "?" : player.getName()) + ": " + job.placed + " placed, " + job.skipped + " skipped, "
            + job.appliedEntities + " container(s) applied, " + job.skippedEntities + " container(s) skipped"
            + (job.cancelled ? " (cancelled)" : "")
      );
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onQuit(PlayerQuitEvent event) {
      if (event.getPlayer() == null) {
         return;
      }
      UUID uuid = event.getPlayer().getUniqueId();
      this.buffers.remove(uuid);
      this.pushedStatus.remove(uuid);
      Job job = this.jobs.remove(uuid);
      if (job != null) {
         job.cancelled = true;
      }
   }

   private static byte[] gunzip(byte[] compressed) throws IOException {
      try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
         ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(1024, compressed.length * 2));
         byte[] buffer = new byte[8192];
         int read;
         while ((read = in.read(buffer)) > 0) {
            out.write(buffer, 0, read);
            if (out.size() > MAX_RAW_BYTES) {
               throw new IOException("schematic too large to decode");
            }
         }
         return out.toByteArray();
      }
   }

   private static int readVarInt(DataInputStream in) throws IOException {
      int value = 0;
      int position = 0;
      while (position < 32) {
         int current = in.readByte();
         value |= (current & 0x7F) << position;
         if ((current & 0x80) == 0) {
            return value;
         }
         position += 7;
      }
      throw new IOException("varint too big");
   }

   /** Chunks received for one player; all access is synchronized on the buffer. */
   private static final class Buffer {
      private int chunks;
      private byte[][] parts = new byte[0][];
      private int received;
      private long bytes;

      synchronized boolean add(int chunks, int index, byte[] data) {
         // Un nouvel envoi commence toujours par le morceau 0 : on repart de zero
         // (index 0 avec d'anciennes donnees, ou taille de decoupage differente).
         if (index == 0 || this.chunks != chunks || this.parts.length != chunks) {
            this.chunks = chunks;
            this.parts = new byte[chunks][];
            this.received = 0;
            this.bytes = 0L;
         }
         if (this.parts[index] != null) {
            return false;
         }
         this.parts[index] = data;
         this.received++;
         this.bytes += data.length;
         return true;
      }

      synchronized long bytes() {
         return this.bytes;
      }

      synchronized boolean complete() {
         return this.received == this.chunks;
      }

      synchronized byte[] join() {
         if (this.received != this.chunks) {
            return null;
         }
         ByteArrayOutputStream out = new ByteArrayOutputStream((int) Math.min(Integer.MAX_VALUE, Math.max(1024L, this.bytes)));
         for (byte[] part : this.parts) {
            if (part == null) {
               return null;
            }
            out.write(part, 0, part.length);
         }
         return out.toByteArray();
      }
   }

   private static final class Job {
      final UUID playerId;
      final int[] xs;
      final int[] ys;
      final int[] zs;
      final int[] paletteIndex;
      final BlockData[] states;
      final int count;
      final int[] entityX;
      final int[] entityY;
      final int[] entityZ;
      final String[] entitySnbt;
      final int entityCount;
      final long started = System.currentTimeMillis();
      int position;
      int placed;
      int skipped;
      int appliedEntities;
      int skippedEntities;
      volatile boolean cancelled;
      boolean finished;

      Job(
         UUID playerId,
         int[] xs,
         int[] ys,
         int[] zs,
         int[] paletteIndex,
         BlockData[] states,
         int count,
         int[] entityX,
         int[] entityY,
         int[] entityZ,
         String[] entitySnbt,
         int entityCount
      ) {
         this.playerId = playerId;
         this.xs = xs;
         this.ys = ys;
         this.zs = zs;
         this.paletteIndex = paletteIndex;
         this.states = states;
         this.count = count;
         this.entityX = entityX;
         this.entityY = entityY;
         this.entityZ = entityZ;
         this.entitySnbt = entitySnbt;
         this.entityCount = entityCount;
      }
   }
}
