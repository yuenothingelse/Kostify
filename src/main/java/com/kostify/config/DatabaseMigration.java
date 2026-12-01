package com.kostify.config;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Migrasi skema otomatis (idempotent) agar database lama tetap bisa dipakai
 * setelah fitur metode pembayaran + bukti transfer ditambahkan.
 */
public class DatabaseMigration {

    public static void jalankan() {
        try (Connection conn = DatabaseConfig.getConnection();
             Statement st = conn.createStatement()) {

            if (!kolomAda(conn, "pembayaran", "metode")) {
                st.executeUpdate("ALTER TABLE pembayaran ADD COLUMN metode ENUM('Lunas','50/50','Cicil') NULL AFTER nominal");
            }

            String tipeStatus = tipeKolom(conn, "pembayaran", "status");
            if (tipeStatus != null && !tipeStatus.contains("Sebagian")) {
                st.executeUpdate("ALTER TABLE pembayaran MODIFY COLUMN status "
                        + "ENUM('Lunas','Belum Lunas','Jatuh Tempo','Sebagian') NOT NULL DEFAULT 'Belum Lunas'");
            }

            st.executeUpdate("CREATE TABLE IF NOT EXISTS pembayaran_detail ("
                    + "id_detail INT AUTO_INCREMENT PRIMARY KEY, "
                    + "id_pembayaran INT NOT NULL, "
                    + "tanggal_bayar DATE NOT NULL, "
                    + "nominal DECIMAL(12,2) NOT NULL, "
                    + "bukti_path VARCHAR(255) NULL, "
                    + "catatan VARCHAR(255) NULL, "
                    + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                    + "CONSTRAINT fk_detail_pembayaran FOREIGN KEY (id_pembayaran) "
                    + "REFERENCES pembayaran(id_pembayaran) ON DELETE CASCADE ON UPDATE CASCADE)");

            // Tagihan lama yang sudah Lunas (sebelum fitur ini) dibuatkan satu baris detail tanpa bukti
            // supaya total pendapatan di dashboard tetap sama.
            st.executeUpdate("INSERT INTO pembayaran_detail (id_pembayaran, tanggal_bayar, nominal, bukti_path, catatan) "
                    + "SELECT p.id_pembayaran, COALESCE(p.tanggal_bayar, CURRENT_DATE()), p.nominal, NULL, "
                    + "'Pembayaran lama (sebelum fitur metode)' "
                    + "FROM pembayaran p WHERE p.status = 'Lunas' "
                    + "AND NOT EXISTS (SELECT 1 FROM pembayaran_detail d WHERE d.id_pembayaran = p.id_pembayaran)");
            st.executeUpdate("UPDATE pembayaran SET metode = 'Lunas' WHERE status = 'Lunas' AND metode IS NULL");
        } catch (SQLException e) {
            System.err.println("[Kostify] Migrasi database dilewati: " + e.getMessage());
        }
    }

    private static boolean kolomAda(Connection conn, String tabel, String kolom) throws SQLException {
        return tipeKolom(conn, tabel, kolom) != null;
    }

    private static String tipeKolom(Connection conn, String tabel, String kolom) throws SQLException {
        String sql = "SELECT COLUMN_TYPE FROM information_schema.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tabel);
            ps.setString(2, kolom);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }
}
