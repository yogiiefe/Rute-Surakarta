package solo;

import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import java.util.*;
import static solo.Jaringan.*;
import static solo.Studi.*;

public final class Main {
    private static final String BANTUAN="""
            Rute Surakarta | Java 17+
            java -jar Rute-Surakarta.jar
            java -jar Rute-Surakarta.jar lokasi
            java -jar Rute-Surakarta.jar rute padat RS GEDE [--peta rute.geojson]
            java -jar Rute-Surakarta.jar kurir padat TRI KLEWER BUKU GEDE CINDERA BANJAR KEMBANG [--peta tur.geojson]
            java -jar Rute-Surakarta.jar eksperimen [folder-hasil]
            Skenario: lancar, sedang, padat. Argumen pertama kurir sesudah skenario adalah depot.
            """;
    public static void main(String[] argv) {
        try { run(argv); }
        catch (Exception ex) {
            System.err.println("Gagal: "+ex.getMessage());
            System.exit(1);
        }
    }
    private static void run(String[] args) throws Exception {
        if (args.length>0 && Set.of("--help","-h","bantuan").contains(args[0])) { System.out.print(BANTUAN); return; }
        var semua=Jaringan.muat();
        if (args.length==0 || (args.length==1 && args[0].equals("desktop"))) {
            if (GraphicsEnvironment.isHeadless()) throw new IllegalArgumentException("Desktop memerlukan tampilan grafis. Gunakan perintah rute atau kurir.");
            Desktop.buka(semua); return;
        }
        if (args[0].equals("lokasi") && args.length==1) {
            System.out.println("Kode       Lokasi acuan                         Pemetaan ke jalan");
            for (Lokasi p:semua.get("padat").lokasi().values())
                System.out.printf("%-10s %-37s %s m%n",p.kode(),p.nama(),Desktop.fmt(p.snap(),1));
            return;
        }
        if (args[0].equals("eksperimen") && args.length<=2) {
            Path dir=Path.of(args.length==2 ? args[1] : "hasil-java");
            Eksperimen.jalankan(semua,dir);
            System.out.println("36 kasus A–B dan 60 kasus tur selesai. Hasil: "+dir.toAbsolutePath());
            return;
        }
        if (args.length<4 || !Set.of("rute","kurir").contains(args[0])) throw new IllegalArgumentException(BANTUAN);
        Graf g=semua.get(args[1].toLowerCase(Locale.ROOT));
        if (g==null) throw new IllegalArgumentException("Skenario tersedia: "+String.join(", ",SKENARIO));
        var kode=new ArrayList<>(Arrays.asList(args).subList(2,args.length));
        Path ekspor=null; int i=kode.indexOf("--peta");
        if (i>=0) {
            if (i!=kode.size()-2) throw new IllegalArgumentException("Letakkan --peta nama.geojson di akhir perintah.");
            ekspor=Path.of(kode.get(i+1)); kode.subList(i,kode.size()).clear();
        }
        Hasil h=args[0].equals("rute") ? Studi.ab(g,kode,2,5) : Studi.tur(g,kode,2,5);
        System.out.println("Skenario "+g.skenario()+" (simulasi)");
        for (Rute r:h.rute()) {
            System.out.printf("%-17s %s menit | %s km | %s ms | %s%n",r.metode(),Desktop.fmt(r.detik()/60,2),
                    Desktop.fmt(r.meter()/1000,2),Desktop.fmt(r.medianMs(),3),h.tur()
                    ? "selisih "+Desktop.fmt(r.gap(),2)+"% | "+r.kodeUrutan()
                    : r.simpul()+" simpul | "+r.cek()+" pemeriksaan busur");
        }
        if (h.tur()) System.out.println("Pembentukan matriks bersama: "+Desktop.fmt(h.matriksMs(),2)+" ms");
        if (ekspor!=null) { Studi.ekspor(h,ekspor); System.out.println("GeoJSON: "+ekspor.toAbsolutePath()); }
    }
}

