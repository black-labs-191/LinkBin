package com.blacklabs.datashelf.souls;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

public final class AttachmentCacheTest {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static void reject(File out, int size, int count, AttachmentCache.Parts parts) throws Exception {
        try { AttachmentCache.write(out, size, count, parts); throw new AssertionError(); }
        catch (IOException expected) { check(!out.exists()); }
    }
    public static void main(String[] args) throws Exception {
        File dir = Files.createTempDirectory("souls-test").toFile();
        File out = AttachmentCache.target(dir, "chat1", "a");
        check(!out.equals(AttachmentCache.target(dir, "chat2", "a")));
        check(!out.equals(AttachmentCache.target(dir, "chat1", "b")));
        check(AttachmentCache.safeName("../photo.jpg").equals(".._photo.jpg"));
        check(AttachmentCache.safeName("..").equals("attachment"));
        check(AttachmentCache.safeName("photo.jpg").equals("photo.jpg"));
        reject(out, 0, 1, i -> new byte[0]);
        reject(out, 2, 2, i -> i == 0 ? new byte[]{1} : null);
        reject(out, 3, 1, i -> new byte[2]);
        reject(out, 1, 1, i -> new byte[2]);
        reject(out, 2, 2, i -> { if (i == 1) throw new IOException(); return new byte[1]; });
        AttachmentCache.write(out, 3, 2, i -> i == 0 ? new byte[]{1,2} : new byte[]{3});
        check(Arrays.equals(Files.readAllBytes(out.toPath()), new byte[]{1,2,3}));
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<File>> results = new ArrayList<>();
            for (int j=0; j<32; j++) {
                final byte b = (byte)j;
                results.add(pool.submit(() -> AttachmentCache.write(out, 2, 2, i -> new byte[]{b})));
            }
            for (Future<File> f : results) check(f.get().equals(out));
        } finally { pool.shutdownNow(); }
        byte[] data = Files.readAllBytes(out.toPath());
        check(data.length == 2 && data[0] == data[1]);
        check(out.getParentFile().list().length == 1);
        check(out.delete() && out.getParentFile().delete() && new File(dir,"souls").delete() && dir.delete());
        System.out.println("Attachment cache checks passed");
    }
}
