package sh.aki.boundpack.pack;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.TreeMap;

/**
 * The stored form of a backpack: slot number to the item's bytes. Items are serialized by the server
 * (which records the data version, so newer servers can upgrade them); this class only frames them.
 */
public final class PackCodec {

    static final int FORMAT = 2;
    public static final int MAX_SLOTS = Shape.STRIDE * Shape.MAX_PAGES;

    private PackCodec() {
    }

    public static byte[] encode(Map<Integer, byte[]> slots) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeByte(FORMAT);
            out.writeShort(slots.size());
            for (Map.Entry<Integer, byte[]> e : new TreeMap<>(slots).entrySet()) {
                int slot = e.getKey();
                if (slot < 0 || slot >= MAX_SLOTS) {
                    throw new IllegalArgumentException("slot out of range: " + slot);
                }
                out.writeShort(slot);
                out.writeInt(e.getValue().length);
                out.write(e.getValue());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** @throws IllegalArgumentException when the data is damaged or from a newer format */
    public static Map<Integer, byte[]> decode(byte[] data) {
        Map<Integer, byte[]> slots = new TreeMap<>();
        if (data == null || data.length == 0) {
            return slots;
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            int format = in.readUnsignedByte();
            if (format != 1 && format != FORMAT) {
                throw new IllegalArgumentException("unknown backpack format " + format);
            }
            int count = in.readUnsignedShort();
            if (count > MAX_SLOTS) {
                throw new IllegalArgumentException("too many slots: " + count);
            }
            for (int i = 0; i < count; i++) {
                // format 1 (before pages) stored slots as one byte
                int slot = format == 1 ? in.readUnsignedByte() : in.readUnsignedShort();
                int length = in.readInt();
                if (slot >= MAX_SLOTS || length <= 0 || length > in.available()) {
                    throw new IllegalArgumentException("damaged backpack data");
                }
                if (slots.put(slot, in.readNBytes(length)) != null) {
                    throw new IllegalArgumentException("slot stored twice: " + slot);
                }
            }
            if (in.available() > 0) {
                throw new IllegalArgumentException("trailing data in backpack");
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("damaged backpack data", e);
        }
        return slots;
    }
}
