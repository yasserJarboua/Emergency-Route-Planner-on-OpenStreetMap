package com.erp.api;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Keeps the answers of the web APIs in a folder, one file per request.
 *
 * The file name is the SHA-256 hash of the request (method, URL and body), so any
 * request maps to a short, safe file name.
 */
public final class DiskCache {

    private final Path folder;

    public DiskCache(Path folder) {
        this.folder = folder;
    }

    public Optional<byte[]> read(String key) {
        Path file = folder.resolve(fileName(key));
        try {
            return Files.exists(file) ? Optional.of(Files.readAllBytes(file)) : Optional.empty();
        } catch (IOException e) {
            return Optional.empty();   // an unreadable cache file is the same as no cache
        }
    }

    public void write(String key, byte[] content) throws IOException {
        Files.createDirectories(folder);
        // Write to a temporary file first so a crash never leaves half a file in the cache.
        Path temp = Files.createTempFile(folder, "part", ".tmp");
        Files.write(temp, content);
        Files.move(temp, folder.resolve(fileName(key)), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    static String fileName(String key) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);   // SHA-256 exists in every Java runtime
        }
    }
}
