package com.kostify.dao;

import com.kostify.config.DatabaseConfig;
import com.kostify.model.Pembayaran;
import com.kostify.model.PembayaranDetail;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PembayaranDAO {

    private static final String SELECT_COLS =
            "SELECT p.id_pembayaran, p.kode_pembayaran, p.id_penghuni, p.penghuni, p.no_hp, p.no_kamar, " +
            "p.periode, p.tanggal_jatuh_tempo, p.tanggal_bayar, p.nominal, p.metode, p.status, " +
            "(SELECT COALESCE(SUM(d.nominal), 0) FROM pembayaran_detail d " +
            "  WHERE d.id_pembayaran = p.id_pembayaran) AS total_terbayar " +
            "FROM pembayaran p ";

    public List<Pembayaran> tampilkan(String statusFilter, String keyword) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_COLS + "WHERE 1=1 ");

        List<Object> params = new ArrayList<>();
        if (statusFilter != null && !statusFilter.isBlank() && !"Semua".equalsIgnoreCase(statusFilter)) {
            sql.append("AND p.status = ? ");
            params.add(statusFilter.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append("AND (LOWER(p.penghuni) LIKE ? OR LOWER(p.no_kamar) LIKE ? OR LOWER(p.kode_pembayaran) LIKE ? OR LOWER(p.periode) LIKE ?) ");
            String pattern = "%" + keyword.trim().toLowerCase() + "%";
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        sql.append("ORDER BY FIELD(p.status, 'Jatuh Tempo', 'Sebagian', 'Belum Lunas', 'Lunas'), p.tanggal_jatuh_tempo DESC, p.id_pembayaran DESC");

        List<Pembayaran> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                stmt.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    public Pembayaran findById(int idPembayaran) throws SQLException {
        String sql = SELECT_COLS + "WHERE p.id_pembayaran = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, idPembayaran);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    /** Sama seperti findById tetapi mengunci baris di dalam transaksi (mencegah input ganda bersamaan). */
    public Pembayaran findByIdForUpdate(Connection conn, int idPembayaran) throws SQLException {
        String sql = SELECT_COLS + "WHERE p.id_pembayaran = ? FOR UPDATE";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, idPembayaran);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    /** Mengisi riwayat (detail pembayaran) untuk semua tagihan dalam daftar dengan satu query. */
    public void isiRiwayat(List<Pembayaran> daftar) throws SQLException {
        if (daftar == null || daftar.isEmpty()) return;

        Map<Integer, Pembayaran> byId = new HashMap<>();
        StringBuilder in = new StringBuilder();
        for (Pembayaran p : daftar) {
            byId.put(p.getIdPembayaran(), p);
            p.getRiwayat().clear();
            if (in.length() > 0) in.append(",");
            in.append("?");
        }

        String sql = "SELECT id_detail, id_pembayaran, tanggal_bayar, nominal, bukti_path, catatan " +
                     "FROM pembayaran_detail WHERE id_pembayaran IN (" + in + ") " +
                     "ORDER BY tanggal_bayar ASC, id_detail ASC";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            int idx = 1;
            for (Pembayaran p : daftar) {
                stmt.setInt(idx++, p.getIdPembayaran());
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    PembayaranDetail d = new PembayaranDetail();
                    d.setIdDetail(rs.getInt("id_detail"));
                    d.setIdPembayaran(rs.getInt("id_pembayaran"));
                    Date tgl = rs.getDate("tanggal_bayar");
                    d.setTanggalBayar(tgl != null ? tgl.toLocalDate() : null);
                    d.setNominal(rs.getBigDecimal("nominal"));
                    d.setBuktiPath(rs.getString("bukti_path"));
                    d.setCatatan(rs.getString("catatan"));
                    Pembayaran induk = byId.get(d.getIdPembayaran());
                    if (induk != null) induk.getRiwayat().add(d);
                }
            }
        }
    }

    public int hitungDetail(Connection conn, int idPembayaran) throws SQLException {
        String sql = "SELECT COUNT(*) FROM pembayaran_detail WHERE id_pembayaran = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, idPembayaran);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public void tambahDetail(Connection conn, PembayaranDetail d) throws SQLException {
        String sql = "INSERT INTO pembayaran_detail (id_pembayaran, tanggal_bayar, nominal, bukti_path, catatan) " +
                     "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, d.getIdPembayaran());
            stmt.setDate(2, Date.valueOf(d.getTanggalBayar()));
            stmt.setBigDecimal(3, d.getNominal());
            if (d.getBuktiPath() != null) {
                stmt.setString(4, d.getBuktiPath());
            } else {
                stmt.setNull(4, Types.VARCHAR);
            }
            if (d.getCatatan() != null && !d.getCatatan().isBlank()) {
                String c = d.getCatatan().trim();
                stmt.setString(5, c.length() > 255 ? c.substring(0, 255) : c);
            } else {
                stmt.setNull(5, Types.VARCHAR);
            }
            stmt.executeUpdate();
        }
    }

    /** Memperbarui metode, status, dan tanggal bayar (null = belum lunas) pada tagihan. */
    public void updateStatusPembayaran(Connection conn, int idPembayaran, String metode,
                                       String status, java.time.LocalDate tanggalBayar) throws SQLException {
        String sql = "UPDATE pembayaran SET metode = ?, status = ?, tanggal_bayar = ? WHERE id_pembayaran = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            if (metode != null) {
                stmt.setString(1, metode);
            } else {
                stmt.setNull(1, Types.VARCHAR);
            }
            stmt.setString(2, status);
            if (tanggalBayar != null) {
                stmt.setDate(3, Date.valueOf(tanggalBayar));
            } else {
                stmt.setNull(3, Types.DATE);
            }
            stmt.setInt(4, idPembayaran);
            stmt.executeUpdate();
        }
    }

    public boolean existsTagihan(Connection conn, int idPenghuni, String periode) throws SQLException {
        String sql = "SELECT COUNT(*) FROM pembayaran WHERE id_penghuni = ? AND periode = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, idPenghuni);
            stmt.setString(2, periode);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    public void tambah(Connection conn, Pembayaran p) throws SQLException {
        String sql = "INSERT INTO pembayaran (kode_pembayaran, id_penghuni, penghuni, no_hp, no_kamar, " +
                     "periode, tanggal_jatuh_tempo, tanggal_bayar, nominal, status) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, p.getKodePembayaran());
            if (p.getIdPenghuni() != null) {
                stmt.setInt(2, p.getIdPenghuni());
            } else {
                stmt.setNull(2, Types.INTEGER);
            }
            stmt.setString(3, p.getPenghuni());
            stmt.setString(4, p.getNoHp());
            stmt.setString(5, p.getNoKamar());
            stmt.setString(6, p.getPeriode());
            stmt.setDate(7, Date.valueOf(p.getTanggalJatuhTempo()));
            if (p.getTanggalBayar() != null) {
                stmt.setDate(8, Date.valueOf(p.getTanggalBayar()));
            } else {
                stmt.setNull(8, Types.DATE);
            }
            stmt.setBigDecimal(9, p.getNominal());
            stmt.setString(10, p.getStatus());
            stmt.executeUpdate();
        }
    }

    public void updateBayar(Pembayaran p) throws SQLException {
        String sql = "UPDATE pembayaran SET status = ?, tanggal_bayar = ? WHERE id_pembayaran = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, p.getStatus());
            stmt.setDate(2, Date.valueOf(p.getTanggalBayar()));
            stmt.setInt(3, p.getIdPembayaran());
            stmt.executeUpdate();
        }
    }

    public void tandaiJatuhTempo(Connection conn) throws SQLException {
        String sql = "UPDATE pembayaran SET status = 'Jatuh Tempo' " +
                     "WHERE status IN ('Belum Lunas', 'Sebagian') AND tanggal_jatuh_tempo < CURRENT_DATE()";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.executeUpdate();
        }
    }

    private Pembayaran mapRow(ResultSet rs) throws SQLException {
        Pembayaran p = new Pembayaran();
        p.setIdPembayaran(rs.getInt("id_pembayaran"));
        p.setKodePembayaran(rs.getString("kode_pembayaran"));
        int idPenghuni = rs.getInt("id_penghuni");
        p.setIdPenghuni(rs.wasNull() ? null : idPenghuni);
        p.setPenghuni(rs.getString("penghuni"));
        p.setNoHp(rs.getString("no_hp"));
        p.setNoKamar(rs.getString("no_kamar"));
        p.setPeriode(rs.getString("periode"));
        Date jatuhTempo = rs.getDate("tanggal_jatuh_tempo");
        p.setTanggalJatuhTempo(jatuhTempo != null ? jatuhTempo.toLocalDate() : null);
        Date bayar = rs.getDate("tanggal_bayar");
        p.setTanggalBayar(bayar != null ? bayar.toLocalDate() : null);
        p.setNominal(rs.getBigDecimal("nominal"));
        p.setMetode(rs.getString("metode"));
        p.setStatus(rs.getString("status"));
        p.setTotalTerbayar(rs.getBigDecimal("total_terbayar"));
        return p;
    }
}
