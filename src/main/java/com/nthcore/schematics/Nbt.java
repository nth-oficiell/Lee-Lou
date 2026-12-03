package com.nthcore.schematics;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lecteur et ecrivain NBT minimal, suffisant pour les schematiques Sponge
 * (v2 et v3). Aucune dependance externe : le format est implemente ici.
 *
 * <p>Types supportes : Byte, Short, Int, Long, Float, Double, byte[],
 * String, List, Compound, int[] et long[].</p>
 */
public final class Nbt {

    private static final int MAX_COLLECTION = 16_000_000;

    private Nbt() {
    }

    /** Compound NBT, avec quelques accesseurs tolerants. */
    public static final class Compound extends LinkedHashMap<String, Object> {

        private static final long serialVersionUID = 1L;

        public int getInt(String key, int def) {
            Object value = get(key);
            return value instanceof Number number ? number.intValue() : def;
        }

        public long getLong(String key, long def) {
            Object value = get(key);
            return value instanceof Number number ? number.longValue() : def;
        }

        public String getString(String key, String def) {
            Object value = get(key);
            return value instanceof String string ? string : def;
        }

        public byte[] getBytes(String key) {
            Object value = get(key);
            return value instanceof byte[] bytes ? bytes : null;
        }

        public Compound getCompound(String key) {
            Object value = get(key);
            return value instanceof Compound compound ? compound : null;
        }
    }

    public static Compound read(DataInputStream in) throws IOException {
        int type = in.readUnsignedByte();
        if (type != 10) {
            throw new IOException("NBT : la racine n'est pas un compound (" + type + ")");
        }
        readName(in);
        Object payload = readPayload(in, type);
        if (!(payload instanceof Compound compound)) {
            throw new IOException("NBT : racine invalide");
        }
        return compound;
    }

    public static void write(DataOutputStream out, Compound root) throws IOException {
        out.writeByte(10);
        writeName(out, "");
        writePayload(out, root);
        out.flush();
    }

    // ------------------------------------------------------------------ lecture

    private static Object readPayload(DataInputStream in, int type) throws IOException {
        return switch (type) {
            case 1 -> in.readByte();
            case 2 -> in.readShort();
            case 3 -> in.readInt();
            case 4 -> in.readLong();
            case 5 -> in.readFloat();
            case 6 -> in.readDouble();
            case 7 -> {
                int length = in.readInt();
                checkLength(length);
                byte[] bytes = new byte[length];
                in.readFully(bytes);
                yield bytes;
            }
            case 8 -> readName(in);
            case 9 -> {
                int elementType = in.readUnsignedByte();
                int length = in.readInt();
                checkLength(length);
                List<Object> list = new ArrayList<>(length);
                for (int i = 0; i < length; i++) {
                    list.add(readPayload(in, elementType));
                }
                yield list;
            }
            case 10 -> {
                Compound compound = new Compound();
                while (true) {
                    int tag = in.readUnsignedByte();
                    if (tag == 0) {
                        break;
                    }
                    String name = readName(in);
                    compound.put(name, readPayload(in, tag));
                }
                yield compound;
            }
            case 11 -> {
                int length = in.readInt();
                checkLength(length);
                int[] values = new int[length];
                for (int i = 0; i < length; i++) {
                    values[i] = in.readInt();
                }
                yield values;
            }
            case 12 -> {
                int length = in.readInt();
                checkLength(length);
                long[] values = new long[length];
                for (int i = 0; i < length; i++) {
                    values[i] = in.readLong();
                }
                yield values;
            }
            default -> throw new IOException("NBT : type inconnu " + type);
        };
    }

    private static String readName(DataInputStream in) throws IOException {
        int length = in.readUnsignedShort();
        byte[] bytes = new byte[length];
        in.readFully(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void checkLength(int length) throws IOException {
        if (length < 0 || length > MAX_COLLECTION) {
            throw new IOException("NBT : longueur invalide " + length);
        }
    }

    // ------------------------------------------------------------------ ecriture

    private static void writeTag(DataOutputStream out, String name, Object value) throws IOException {
        out.writeByte(typeOf(value));
        writeName(out, name);
        writePayload(out, value);
    }

    private static void writePayload(DataOutputStream out, Object value) throws IOException {
        if (value instanceof Compound compound) {
            for (Map.Entry<String, Object> entry : compound.entrySet()) {
                writeTag(out, entry.getKey(), entry.getValue());
            }
            out.writeByte(0);
        } else if (value instanceof List<?> list) {
            int elementType = list.isEmpty() ? 0 : typeOf(list.get(0));
            out.writeByte(elementType);
            out.writeInt(list.size());
            for (Object element : list) {
                writePayload(out, element);
            }
        } else if (value instanceof Byte number) {
            out.writeByte(number);
        } else if (value instanceof Short number) {
            out.writeShort(number);
        } else if (value instanceof Integer number) {
            out.writeInt(number);
        } else if (value instanceof Long number) {
            out.writeLong(number);
        } else if (value instanceof Float number) {
            out.writeFloat(number);
        } else if (value instanceof Double number) {
            out.writeDouble(number);
        } else if (value instanceof byte[] bytes) {
            out.writeInt(bytes.length);
            out.write(bytes);
        } else if (value instanceof String text) {
            writeName(out, text);
        } else if (value instanceof int[] values) {
            out.writeInt(values.length);
            for (int number : values) {
                out.writeInt(number);
            }
        } else if (value instanceof long[] values) {
            out.writeInt(values.length);
            for (long number : values) {
                out.writeLong(number);
            }
        } else {
            throw new IOException("NBT : valeur non supportee " + (value == null ? "null" : value.getClass()));
        }
    }

    private static int typeOf(Object value) throws IOException {
        if (value instanceof Byte) {
            return 1;
        }
        if (value instanceof Short) {
            return 2;
        }
        if (value instanceof Integer) {
            return 3;
        }
        if (value instanceof Long) {
            return 4;
        }
        if (value instanceof Float) {
            return 5;
        }
        if (value instanceof Double) {
            return 6;
        }
        if (value instanceof byte[]) {
            return 7;
        }
        if (value instanceof String) {
            return 8;
        }
        if (value instanceof List<?>) {
            return 9;
        }
        if (value instanceof Compound) {
            return 10;
        }
        if (value instanceof int[]) {
            return 11;
        }
        if (value instanceof long[]) {
            return 12;
        }
        throw new IOException("NBT : type non supporte " + (value == null ? "null" : value.getClass()));
    }

    private static void writeName(DataOutputStream out, String name) throws IOException {
        byte[] bytes = name.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > 65535) {
            throw new IOException("NBT : nom trop long");
        }
        out.writeShort(bytes.length);
        out.write(bytes);
    }
}
