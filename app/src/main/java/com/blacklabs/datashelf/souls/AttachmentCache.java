package com.blacklabs.datashelf.souls;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.UUID;

/** Only complete files are visible to the player and external viewers. */
final class AttachmentCache {
    private AttachmentCache() {}

    static File target(File cache, String chat, String message) {
        UUID key = UUID.nameUUIDFromBytes((chat + "/" + message).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return new File(cache, "souls/media/" + key);
    }

    static String safeName(String name) {
        String leaf = name.replaceAll("[/\\\\\\p{Cntrl}]", "_").trim();
        if (leaf.isEmpty() || leaf.equals(".") || leaf.equals("..")) return "attachment";
        return leaf.length() > 80 ? leaf.substring(leaf.length() - 80) : leaf;
    }

    interface Parts { byte[] read(int index) throws IOException; }

    static File write(File out, long size, int count, Parts parts) throws IOException {
        if (size <= 0 || count <= 0) throw new IOException("Empty attachment");
        File dir = out.getParentFile();
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) throw new IOException("Cache unavailable");
        File tmp = File.createTempFile("media-", ".part", dir);
        try {
            long remaining = size;
            try (FileOutputStream stream = new FileOutputStream(tmp)) {
                for (int i = 0; i < count; i++) {
                    byte[] bytes = parts.read(i);
                    if (bytes == null || bytes.length == 0 || bytes.length > remaining)
                        throw new IOException("Invalid attachment part");
                    stream.write(bytes);
                    remaining -= bytes.length;
                }
            }
            if (remaining != 0 || !tmp.renameTo(out)) throw new IOException("Incomplete attachment");
            return out;
        } finally {
            tmp.delete();
        }
    }
}
