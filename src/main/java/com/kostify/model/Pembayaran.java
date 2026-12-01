package com.kostify.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Pembayaran {
    private int idPembayaran;
    private String kodePembayaran;
    private Integer idPenghuni;
    private String penghuni;
    private String noHp;
    private String noKamar;
    private String periode;
    private LocalDate tanggalJatuhTempo;
    private LocalDate tanggalBayar;
    private BigDecimal nominal;
    private String status; // "Lunas" | "Belum Lunas" | "Jatuh Tempo" | "Sebagian"
    private String metode; // "Lunas" | "50/50" | "Cicil" (null sebelum input pertama)
    private BigDecimal totalTerbayar = BigDecimal.ZERO;
    private List<PembayaranDetail> riwayat = new ArrayList<>();

    public Pembayaran() {}

    public void bayar(LocalDate tanggalBayar) {
        this.status = "Lunas";
        this.tanggalBayar = tanggalBayar != null ? tanggalBayar : LocalDate.now();
    }

    /** Sisa tagihan (tidak pernah negatif). */
    public BigDecimal getSisa() {
        if (nominal == null) return BigDecimal.ZERO;
        BigDecimal sisa = nominal.subtract(totalTerbayar != null ? totalTerbayar : BigDecimal.ZERO);
        return sisa.signum() < 0 ? BigDecimal.ZERO : sisa;
    }

    public String getMetode() { return metode; }
    public void setMetode(String metode) { this.metode = metode; }

    public BigDecimal getTotalTerbayar() { return totalTerbayar; }
    public void setTotalTerbayar(BigDecimal totalTerbayar) {
        this.totalTerbayar = totalTerbayar != null ? totalTerbayar : BigDecimal.ZERO;
    }

    public List<PembayaranDetail> getRiwayat() { return riwayat; }
    public void setRiwayat(List<PembayaranDetail> riwayat) {
        this.riwayat = riwayat != null ? riwayat : new ArrayList<>();
    }

    public int getIdPembayaran() { return idPembayaran; }
    public void setIdPembayaran(int idPembayaran) { this.idPembayaran = idPembayaran; }

    public String getKodePembayaran() { return kodePembayaran; }
    public void setKodePembayaran(String kodePembayaran) { this.kodePembayaran = kodePembayaran; }

    public Integer getIdPenghuni() { return idPenghuni; }
    public void setIdPenghuni(Integer idPenghuni) { this.idPenghuni = idPenghuni; }

    public String getPenghuni() { return penghuni; }
    public void setPenghuni(String penghuni) { this.penghuni = penghuni; }

    public String getNoHp() { return noHp; }
    public void setNoHp(String noHp) { this.noHp = noHp; }

    public String getNoKamar() { return noKamar; }
    public void setNoKamar(String noKamar) { this.noKamar = noKamar; }

    public String getPeriode() { return periode; }
    public void setPeriode(String periode) { this.periode = periode; }

    public LocalDate getTanggalJatuhTempo() { return tanggalJatuhTempo; }
    public void setTanggalJatuhTempo(LocalDate tanggalJatuhTempo) { this.tanggalJatuhTempo = tanggalJatuhTempo; }

    public LocalDate getTanggalBayar() { return tanggalBayar; }
    public void setTanggalBayar(LocalDate tanggalBayar) { this.tanggalBayar = tanggalBayar; }

    public BigDecimal getNominal() { return nominal; }
    public void setNominal(BigDecimal nominal) { this.nominal = nominal; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}