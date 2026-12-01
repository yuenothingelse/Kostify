package com.kostify.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Satu kali input pembayaran (termin/cicilan) beserta foto bukti transfernya. */
public class PembayaranDetail {
    private int idDetail;
    private int idPembayaran;
    private LocalDate tanggalBayar;
    private BigDecimal nominal;
    private String buktiPath; // nama file di folder uploads/bukti (boleh null untuk data lama)
    private String catatan;

    public PembayaranDetail() {}

    public int getIdDetail() { return idDetail; }
    public void setIdDetail(int idDetail) { this.idDetail = idDetail; }

    public int getIdPembayaran() { return idPembayaran; }
    public void setIdPembayaran(int idPembayaran) { this.idPembayaran = idPembayaran; }

    public LocalDate getTanggalBayar() { return tanggalBayar; }
    public void setTanggalBayar(LocalDate tanggalBayar) { this.tanggalBayar = tanggalBayar; }

    public BigDecimal getNominal() { return nominal; }
    public void setNominal(BigDecimal nominal) { this.nominal = nominal; }

    public String getBuktiPath() { return buktiPath; }
    public void setBuktiPath(String buktiPath) { this.buktiPath = buktiPath; }

    public String getCatatan() { return catatan; }
    public void setCatatan(String catatan) { this.catatan = catatan; }
}
