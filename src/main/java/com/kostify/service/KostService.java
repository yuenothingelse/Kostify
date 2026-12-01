package com.kostify.service;

import com.kostify.config.DatabaseConfig;
import com.kostify.dao.KamarDAO;
import com.kostify.dao.PembayaranDAO;
import com.kostify.dao.PenghuniDAO;
import com.kostify.dao.PengelolaDAO;
import com.kostify.model.Kamar;
import com.kostify.model.Pembayaran;
import com.kostify.model.PembayaranDetail;
import com.kostify.model.Penghuni;
import com.kostify.model.Pengelola;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class KostService {

    private final PengelolaDAO pengelolaDAO = new PengelolaDAO();
    private final KamarDAO kamarDAO = new KamarDAO();
    private final PenghuniDAO penghuniDAO = new PenghuniDAO();
    private final PembayaranDAO pembayaranDAO = new PembayaranDAO();
    private final TagihanOtomatisService tagihanService =
            new TagihanOtomatisService(penghuniDAO, kamarDAO, pembayaranDAO);

    private Pengelola pengelolaAktif;

    public Pengelola login(String email, String password) throws SQLException {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            throw new IllegalArgumentException("Email dan password wajib diisi.");
        }
        Pengelola user = pengelolaDAO.findByEmail(email);
        if (user == null || !user.login(email, password)) {
            throw new IllegalArgumentException("Data Tidak Cocok. Periksa kembali email dan password.");
        }
        this.pengelolaAktif = user;
        tagihanService.sinkronkanTagihanPeriodeBerjalan();
        return user;
    }

    public void logout() {
        if (this.pengelolaAktif != null) {
            this.pengelolaAktif.logout();
            this.pengelolaAktif = null;
        }
    }

    public Pengelola getPengelolaAktif() {
        return pengelolaAktif;
    }

    public Map<String, Object> getDashboardData() throws SQLException {
        tagihanService.sinkronkanTagihanPeriodeBerjalan();

        List<Kamar> semuaKamar = kamarDAO.tampilkan("Semua", null);
        int totalKamar = semuaKamar.size();
        int kamarTerisi = 0;
        int kamarKosong = 0;
        for (Kamar k : semuaKamar) {
            if ("Terisi".equalsIgnoreCase(k.getStatus())) kamarTerisi++;
            else kamarKosong++;
        }

        List<Pembayaran> semuaPembayaran = pembayaranDAO.tampilkan("Semua", null);
        BigDecimal totalPendapatan = BigDecimal.ZERO;
        BigDecimal totalTunggakan = BigDecimal.ZERO;
        int jumlahTunggakan = 0;

        for (Pembayaran pay : semuaPembayaran) {
            // Pendapatan = seluruh uang yang benar-benar sudah diterima (termasuk cicilan/termin sebagian)
            totalPendapatan = totalPendapatan.add(pay.getTotalTerbayar());
            if (!"Lunas".equalsIgnoreCase(pay.getStatus())) {
                // Tunggakan = sisa tagihan yang belum dibayar
                totalTunggakan = totalTunggakan.add(pay.getSisa());
                jumlahTunggakan++;
            }
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("adminNama", pengelolaAktif != null ? pengelolaAktif.getNama() : "Admin 1");
        data.put("totalKamar", totalKamar);
        data.put("kamarTerisi", kamarTerisi);
        data.put("kamarKosong", kamarKosong);
        data.put("totalPendapatan", totalPendapatan);
        data.put("totalTunggakan", totalTunggakan);
        data.put("jumlahTunggakan", jumlahTunggakan);
        data.put("previewKamar", semuaKamar.stream().limit(4).toList());
        return data;
    }

    // --- KAMAR ---
    public List<Kamar> getDaftarKamar(String status, String keyword) throws SQLException {
        return kamarDAO.tampilkan(status, keyword);
    }

    public Kamar tambahKamar(String nomor, String tipe, BigDecimal harga) throws SQLException {
        validasiKamar(nomor, tipe, harga);
        if (kamarDAO.findByNomor(nomor) != null) {
            throw new IllegalArgumentException("Nomor kamar " + nomor.trim() + " sudah terdaftar.");
        }
        Kamar kamar = new Kamar(0, nomor.trim(), tipe.trim(), harga, "Kosong");
        int id = kamarDAO.tambah(kamar);
        kamar.setIdKamar(id);
        return kamar;
    }

    public Kamar ubahKamar(int idKamar, String nomor, String tipe, BigDecimal harga, String status) throws SQLException {
        validasiKamar(nomor, tipe, harga);
        Kamar existing = kamarDAO.findById(idKamar);
        if (existing == null) {
            throw new IllegalArgumentException("Data kamar tidak ditemukan.");
        }
        Kamar duplikat = kamarDAO.findByNomor(nomor);
        if (duplikat != null && duplikat.getIdKamar() != idKamar) {
            throw new IllegalArgumentException("Nomor kamar " + nomor.trim() + " sudah digunakan kamar lain.");
        }
        existing.setNomor(nomor.trim());
        existing.setTipe(tipe.trim());
        existing.setHarga(harga);
        if (status != null && !status.isBlank()) {
            existing.setStatus(status);
        }
        kamarDAO.ubah(existing);
        return existing;
    }

    public void hapusKamar(int idKamar) throws SQLException {
        Kamar existing = kamarDAO.findById(idKamar);
        if (existing == null) {
            throw new IllegalArgumentException("Data kamar tidak ditemukan.");
        }
        kamarDAO.hapus(idKamar);
    }

    // --- PENGHUNI ---
    public List<Penghuni> getDaftarPenghuni(String status, String keyword) throws SQLException {
        return penghuniDAO.tampilkan(status, keyword);
    }

    public Penghuni tambahPenghuni(String nama, String noHp, String alamat, int idKamar,
                                   LocalDate tanggalMasuk, LocalDate tanggalKeluar) throws SQLException {
        validasiPenghuni(nama, noHp, alamat, tanggalMasuk);

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Kamar kamar = kamarDAO.findById(idKamar);
                if (kamar == null) {
                    throw new IllegalArgumentException("Kamar yang dipilih tidak ditemukan.");
                }
                if ("Terisi".equalsIgnoreCase(kamar.getStatus()) && penghuniDAO.countAktifByKamar(conn, idKamar) > 0) {
                    throw new IllegalArgumentException("Kamar " + kamar.getNomor() + " sedang terisi.");
                }

                Penghuni p = new Penghuni();
                p.setNama(nama.trim());
                p.setNoHp(noHp.trim());
                p.setAlamat(alamat.trim());
                p.setIdKamar(kamar.getIdKamar());
                p.setNoKamar(kamar.getNomor());
                p.setTanggalMasuk(tanggalMasuk);
                p.setTanggalKeluar(tanggalKeluar);
                p.setStatusAktif("Aktif");

                int idBaru = penghuniDAO.tambah(conn, p);
                p.setIdPenghuni(idBaru);

                kamarDAO.updateStatus(conn, kamar.getIdKamar(), "Terisi");
                tagihanService.buatTagihanUntukPenghuni(conn, p, tanggalMasuk);

                conn.commit();
                return p;
            } catch (Exception e) {
                conn.rollback();
                if (e instanceof SQLException sqle) throw sqle;
                if (e instanceof IllegalArgumentException iae) throw iae;
                throw new RuntimeException(e);
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public Penghuni ubahPenghuni(int idPenghuni, String nama, String noHp, String alamat,
                                 int idKamarBaru, LocalDate tanggalMasuk, LocalDate tanggalKeluar,
                                 String statusAktif) throws SQLException {
        validasiPenghuni(nama, noHp, alamat, tanggalMasuk);

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Penghuni existing = penghuniDAO.findById(idPenghuni);
                if (existing == null) {
                    throw new IllegalArgumentException("Data penghuni tidak ditemukan.");
                }

                Integer idKamarLama = existing.getIdKamar();
                Kamar kamarBaru = kamarDAO.findById(idKamarBaru);
                if (kamarBaru == null) {
                    throw new IllegalArgumentException("Kamar baru tidak ditemukan.");
                }

                String statusFinal = (statusAktif != null && !statusAktif.isBlank()) ? statusAktif : existing.getStatusAktif();
                if ("Aktif".equalsIgnoreCase(statusFinal)
                        && (idKamarLama == null || idKamarLama != idKamarBaru)
                        && penghuniDAO.countAktifByKamar(conn, idKamarBaru) > 0) {
                    throw new IllegalArgumentException("Kamar " + kamarBaru.getNomor() + " sudah ditempati penghuni aktif lain.");
                }

                existing.setNama(nama.trim());
                existing.setNoHp(noHp.trim());
                existing.setAlamat(alamat.trim());
                existing.setIdKamar(kamarBaru.getIdKamar());
                existing.setNoKamar(kamarBaru.getNomor());
                existing.setTanggalMasuk(tanggalMasuk);
                existing.setTanggalKeluar("Keluar".equalsIgnoreCase(statusFinal) && tanggalKeluar == null
                        ? LocalDate.now() : tanggalKeluar);
                existing.setStatusAktif(statusFinal);

                penghuniDAO.ubah(conn, existing);

                if ("Aktif".equalsIgnoreCase(statusFinal)) {
                    kamarDAO.updateStatus(conn, kamarBaru.getIdKamar(), "Terisi");
                    tagihanService.buatTagihanUntukPenghuni(conn, existing, LocalDate.now());
                } else if (penghuniDAO.countAktifByKamar(conn, kamarBaru.getIdKamar()) == 0) {
                    kamarDAO.updateStatus(conn, kamarBaru.getIdKamar(), "Kosong");
                }

                if (idKamarLama != null && idKamarLama != idKamarBaru) {
                    if (penghuniDAO.countAktifByKamar(conn, idKamarLama) == 0) {
                        kamarDAO.updateStatus(conn, idKamarLama, "Kosong");
                    }
                }

                conn.commit();
                return existing;
            } catch (Exception e) {
                conn.rollback();
                if (e instanceof SQLException sqle) throw sqle;
                if (e instanceof IllegalArgumentException iae) throw iae;
                throw new RuntimeException(e);
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public void keluarPenghuni(int idPenghuni, LocalDate tanggalKeluar) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Penghuni p = penghuniDAO.findById(idPenghuni);
                if (p == null) {
                    throw new IllegalArgumentException("Data penghuni tidak ditemukan.");
                }
                p.setStatusAktif("Keluar");
                p.setTanggalKeluar(tanggalKeluar != null ? tanggalKeluar : LocalDate.now());
                penghuniDAO.ubah(conn, p);

                if (p.getIdKamar() != null && penghuniDAO.countAktifByKamar(conn, p.getIdKamar()) == 0) {
                    kamarDAO.updateStatus(conn, p.getIdKamar(), "Kosong");
                }
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                if (e instanceof SQLException sqle) throw sqle;
                if (e instanceof IllegalArgumentException iae) throw iae;
                throw new RuntimeException(e);
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public void hapusPenghuni(int idPenghuni) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Penghuni p = penghuniDAO.findById(idPenghuni);
                if (p == null) {
                    throw new IllegalArgumentException("Data penghuni tidak ditemukan.");
                }
                Integer idKamar = p.getIdKamar();
                penghuniDAO.hapus(conn, idPenghuni);

                if (idKamar != null && penghuniDAO.countAktifByKamar(conn, idKamar) == 0) {
                    kamarDAO.updateStatus(conn, idKamar, "Kosong");
                }
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                if (e instanceof SQLException sqle) throw sqle;
                if (e instanceof IllegalArgumentException iae) throw iae;
                throw new RuntimeException(e);
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    // --- PEMBAYARAN ---
    public List<Pembayaran> getDaftarPembayaran(String status, String keyword) throws SQLException {
        tagihanService.sinkronkanTagihanPeriodeBerjalan();
        List<Pembayaran> list = pembayaranDAO.tampilkan(status, keyword);
        pembayaranDAO.isiRiwayat(list);
        return list;
    }

    /**
     * Cara lama: melunasi sisa tagihan sekaligus tanpa bukti. Tetap dipertahankan agar API lama
     * tetap berfungsi; UI baru memakai {@link #catatPembayaran}.
     */
    public Pembayaran bayarTagihan(int idPembayaran, LocalDate tanggalBayar) throws SQLException {
        LocalDate tgl = tanggalBayar != null ? tanggalBayar : LocalDate.now();
        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Pembayaran pay = pembayaranDAO.findByIdForUpdate(conn, idPembayaran);
                if (pay == null) {
                    throw new IllegalArgumentException("Data pembayaran tidak ditemukan.");
                }
                BigDecimal sisa = pay.getSisa();
                if (sisa.signum() > 0) {
                    PembayaranDetail d = new PembayaranDetail();
                    d.setIdPembayaran(idPembayaran);
                    d.setTanggalBayar(tgl);
                    d.setNominal(sisa);
                    d.setCatatan("Pelunasan langsung (tanpa bukti)");
                    pembayaranDAO.tambahDetail(conn, d);
                }
                String metode = pay.getMetode() != null ? pay.getMetode() : "Lunas";
                pembayaranDAO.updateStatusPembayaran(conn, idPembayaran, metode, "Lunas", tgl);
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                if (e instanceof SQLException sqle) throw sqle;
                if (e instanceof IllegalArgumentException iae) throw iae;
                throw new RuntimeException(e);
            } finally {
                conn.setAutoCommit(true);
            }
        }
        return muatPembayaranLengkap(idPembayaran);
    }

    /**
     * Mencatat satu kali input pembayaran beserta foto bukti transfer.
     * Metode dipilih pada input pertama lalu terkunci:
     *  - "Lunas": satu kali input sebesar tagihan penuh, otomatis Lunas.
     *  - "50/50": dua termin (50% lalu sisanya), otomatis Lunas setelah termin ke-2.
     *  - "Cicil": bebas berapa kali dan nominal bebas; Lunas hanya lewat {@link #tandaiLunas}.
     */
    public Pembayaran catatPembayaran(int idPembayaran, String metode, BigDecimal nominalInput,
                                      LocalDate tanggalBayar, String catatan, byte[] bukti) throws SQLException {
        if (bukti == null || bukti.length == 0) {
            throw new IllegalArgumentException("Foto bukti transfer wajib diunggah.");
        }
        LocalDate tgl = tanggalBayar != null ? tanggalBayar : LocalDate.now();
        String namaFile = null;

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Pembayaran pay = pembayaranDAO.findByIdForUpdate(conn, idPembayaran);
                if (pay == null) {
                    throw new IllegalArgumentException("Data pembayaran tidak ditemukan.");
                }
                if ("Lunas".equalsIgnoreCase(pay.getStatus())) {
                    throw new IllegalArgumentException("Tagihan ini sudah lunas.");
                }

                int jumlahInput = pembayaranDAO.hitungDetail(conn, idPembayaran);
                String metodeFinal = (jumlahInput == 0 || pay.getMetode() == null)
                        ? normalisasiMetode(metode)
                        : pay.getMetode();

                BigDecimal nominal = hitungNominalInput(metodeFinal, pay.getNominal(),
                        pay.getTotalTerbayar(), jumlahInput, nominalInput);

                boolean lunas = "Lunas".equals(metodeFinal)
                        || ("50/50".equals(metodeFinal) && jumlahInput == 1);
                String statusBaru;
                if (lunas) {
                    statusBaru = "Lunas";
                } else if (pay.getTanggalJatuhTempo() != null && LocalDate.now().isAfter(pay.getTanggalJatuhTempo())) {
                    statusBaru = "Jatuh Tempo";
                } else {
                    statusBaru = "Sebagian";
                }

                namaFile = BuktiTransferStorage.simpan(bukti);

                PembayaranDetail d = new PembayaranDetail();
                d.setIdPembayaran(idPembayaran);
                d.setTanggalBayar(tgl);
                d.setNominal(nominal);
                d.setBuktiPath(namaFile);
                d.setCatatan(catatan);
                pembayaranDAO.tambahDetail(conn, d);
                pembayaranDAO.updateStatusPembayaran(conn, idPembayaran, metodeFinal, statusBaru, lunas ? tgl : null);

                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                if (namaFile != null) BuktiTransferStorage.hapus(namaFile);
                if (e instanceof SQLException sqle) throw sqle;
                if (e instanceof IllegalArgumentException iae) throw iae;
                if (e instanceof IOException) throw new RuntimeException("Gagal menyimpan foto bukti transfer.", e);
                throw new RuntimeException(e);
            } finally {
                conn.setAutoCommit(true);
            }
        }
        return muatPembayaranLengkap(idPembayaran);
    }

    /** Penandaan lunas manual oleh admin; hanya untuk metode Cicil dan setelah ada minimal satu pembayaran. */
    public Pembayaran tandaiLunas(int idPembayaran, LocalDate tanggalLunas) throws SQLException {
        LocalDate tgl = tanggalLunas != null ? tanggalLunas : LocalDate.now();
        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Pembayaran pay = pembayaranDAO.findByIdForUpdate(conn, idPembayaran);
                if (pay == null) {
                    throw new IllegalArgumentException("Data pembayaran tidak ditemukan.");
                }
                if ("Lunas".equalsIgnoreCase(pay.getStatus())) {
                    throw new IllegalArgumentException("Tagihan ini sudah lunas.");
                }
                if (!"Cicil".equals(pay.getMetode())) {
                    throw new IllegalArgumentException("Penandaan lunas manual hanya untuk metode cicil.");
                }
                if (pembayaranDAO.hitungDetail(conn, idPembayaran) == 0) {
                    throw new IllegalArgumentException("Belum ada pembayaran yang dicatat untuk tagihan ini.");
                }
                pembayaranDAO.updateStatusPembayaran(conn, idPembayaran, "Cicil", "Lunas", tgl);
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                if (e instanceof SQLException sqle) throw sqle;
                if (e instanceof IllegalArgumentException iae) throw iae;
                throw new RuntimeException(e);
            } finally {
                conn.setAutoCommit(true);
            }
        }
        return muatPembayaranLengkap(idPembayaran);
    }

    private Pembayaran muatPembayaranLengkap(int idPembayaran) throws SQLException {
        Pembayaran hasil = pembayaranDAO.findById(idPembayaran);
        if (hasil != null) {
            pembayaranDAO.isiRiwayat(Collections.singletonList(hasil));
        }
        return hasil;
    }

    static String normalisasiMetode(String metode) {
        if (metode == null) throw new IllegalArgumentException("Metode pembayaran wajib dipilih.");
        String m = metode.trim();
        if (m.equalsIgnoreCase("Lunas")) return "Lunas";
        if (m.equals("50/50")) return "50/50";
        if (m.equalsIgnoreCase("Cicil")) return "Cicil";
        throw new IllegalArgumentException("Metode pembayaran tidak dikenal: " + m);
    }

    /** Aturan nominal tiap metode. Murni (tanpa database) agar mudah diuji. */
    static BigDecimal hitungNominalInput(String metode, BigDecimal tagihan, BigDecimal terbayar,
                                         int jumlahInput, BigDecimal nominalInput) {
        BigDecimal sudah = terbayar != null ? terbayar : BigDecimal.ZERO;
        BigDecimal sisa = tagihan.subtract(sudah);
        switch (metode) {
            case "Lunas":
                if (jumlahInput > 0) {
                    throw new IllegalArgumentException("Metode lunas langsung hanya untuk satu kali input.");
                }
                return tagihan;
            case "50/50":
                if (jumlahInput == 0) {
                    return tagihan.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
                }
                if (jumlahInput == 1) {
                    return sisa;
                }
                throw new IllegalArgumentException("Metode 50/50 sudah selesai (2 termin).");
            case "Cicil":
                if (nominalInput == null || nominalInput.signum() <= 0) {
                    throw new IllegalArgumentException("Nominal cicilan harus lebih dari 0.");
                }
                if (sisa.signum() <= 0) {
                    throw new IllegalArgumentException("Sisa tagihan sudah 0. Gunakan tombol Tandai Lunas.");
                }
                if (nominalInput.compareTo(sisa) > 0) {
                    throw new IllegalArgumentException("Nominal melebihi sisa tagihan (Rp " + sisa.toPlainString() + ").");
                }
                return nominalInput.setScale(2, RoundingMode.HALF_UP);
            default:
                throw new IllegalArgumentException("Metode pembayaran tidak dikenal: " + metode);
        }
    }

    private void validasiKamar(String nomor, String tipe, BigDecimal harga) {
        if (nomor == null || nomor.isBlank()) throw new IllegalArgumentException("Nomor kamar wajib diisi.");
        if (tipe == null || tipe.isBlank()) throw new IllegalArgumentException("Tipe kamar wajib diisi.");
        if (harga == null || harga.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Harga sewa harus lebih besar dari 0.");
        }
    }

    private void validasiPenghuni(String nama, String noHp, String alamat, LocalDate tanggalMasuk) {
        if (nama == null || nama.isBlank()) throw new IllegalArgumentException("Nama penghuni wajib diisi.");
        if (noHp == null || noHp.isBlank()) throw new IllegalArgumentException("Nomor HP wajib diisi.");
        if (alamat == null || alamat.isBlank()) throw new IllegalArgumentException("Alamat wajib diisi.");
        if (tanggalMasuk == null) throw new IllegalArgumentException("Tanggal masuk wajib diisi.");
    }
}