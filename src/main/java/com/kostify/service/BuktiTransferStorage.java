package com.kostify.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/** Penyimpanan foto bukti transfer di folder uploads/bukti (relatif terhadap folder kerja aplikasi). */
public class BuktiTransferStorage {

    public static final int MAX_BYTES = 5 * 1024 * 1024; // 5 MB
    private static final Path DIR = Paths.get("uploads", "bukti");
    private static final Pattern NAMA_AMAN = Pattern.compile("^[A-Za-z0-9._-]+$");

    /** Memvalidasi (JPG/PNG, maks 5 MB) lalu menyimpan; mengembalikan nama file. */
    public static String simpan(byte[] data) throws IOException {
        if (data == null || data.length == 0) {
            throw new IllegalArgumentException("Foto bukti transfer wajib diunggah.");
        }
        if (data.length > MAX_BYTES) {
            throw new IllegalArgumentException("Ukuran foto bukti maksimal 5 MB.");
        }
        String ext = deteksiEkstensi(data);
        if (ext == null) {
            throw new IllegalArgumentException("Format foto bukti harus JPG atau PNG.");
        }
        Files.createDirectories(DIR);
        String nama = "bukti-" + System.currentTimeMillis() + "-"
                + UUID.randomUUID().toString().substring(0, 8) + "." + ext;
        Files.write(DIR.resolve(nama), data);
        return nama;
    }

    public static void hapus(String nama) {
        if (nama == null || !NAMA_AMAN.matcher(nama).matches()) return;
        try {
            Files.deleteIfExists(DIR.resolve(nama));
        } catch (IOException ignored) {
        }
    }

    /** Mengembalikan path file bila nama aman dan file ada; selain itu null. */
    public static Path cari(String nama) {
        if (nama == null || nama.contains("..") || !NAMA_AMAN.matcher(nama).matches()) return null;
        Path base = DIR.toAbsolutePath().normalize();
        Path file = base.resolve(nama).normalize();
        if (!file.startsWith(base) || !Files.isRegularFile(file)) return null;
        return file;
    }

    public static String contentType(String nama) {
        String n = nama.toLowerCase(Locale.ROOT);
        return n.endsWith(".png") ? "image/png" : "image/jpeg";
    }

    private static String deteksiEkstensi(byte[] d) {
        if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (d.length >= 8 && (d[0] & 0xFF) == 0x89 && d[1] == 0x50 && d[2] == 0x4E && d[3] == 0x47
                && d[4] == 0x0D && d[5] == 0x0A && d[6] == 0x1A && d[7] == 0x0A) {
            return "png";
        }
        return null;
    }
}
