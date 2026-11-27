package solo;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import static solo.Jaringan.*;
import static solo.Algoritma.*;
import static solo.Studi.*;

public final class Verifikasi {
    private static void cek(boolean ok,String pesan) {
        if (!ok) throw new AssertionError(pesan);
    }
    private static void sama(double a,double b) { cek(Math.abs(a-b)<1e-6,"Biaya "+a+" versus "+b); }
    private static void cekGraf(Map<String,Graf> semua) {
        for (Graf g:semua.values()) {
            cek(g.titik().length==2435 && g.jumlahBusur()==4786 && g.lokasi().size()==14,"Ukuran data studi");
            for (Lokasi p:g.lokasi().values()) {
                double[] h=Arrays.stream(g.titik()).mapToDouble(n -> n.jarak(g.titik()[p.simpul()])/g.vmax()).toArray();
                for (int u=0; u<h.length; u++) for (Busur e:g.keluar()[u]) cek(h[u]<=e.detik()+h[e.ke()]+1e-8,"Heuristik tidak konsisten");
            }
        }
    }
    private static void floyd() {
        Titik[] xy=new Titik[5];
        for (int i=0; i<5; i++) xy[i]=new Titik(0,i*.0001);
        Busur[][] adj={{new Busur(1,3,11,true),new Busur(2,8,22,true)},{new Busur(2,4,11,true)},
                {new Busur(3,2,11,true)},{new Busur(0,5,33,true)},{}};
        Graf g=new Graf(xy,adj,10,Map.of(),"uji");
        double[][] m=new double[5][5];
        for (int i=0; i<5; i++) {
            Arrays.fill(m[i],Double.POSITIVE_INFINITY); m[i][i]=0;
            for (Busur e:adj[i]) m[i][e.ke()]=e.detik();
        }
        for (int k=0; k<5; k++) for (int i=0; i<5; i++) for (int j=0; j<5; j++)
            m[i][j]=Math.min(m[i][j],m[i][k]+m[k][j]);
        for (int i=0; i<5; i++) for (int j=0; j<5; j++) for (String name:AB) {
            var p=cari(g,i,j,name); cek(m[i][j]==p.biaya()[j],"Pembanding Floyd-Warshall");
            if (Double.isFinite(m[i][j])) {
                var route=p.lintasan(i,j); double cost=0;
                for (int k=1; k<route.size(); k++) cost+=g.busur(route.get(k-1),route.get(k)).detik();
                sama(cost,m[i][j]);
            }
        }
    }
    private static double brute(double[][] m,int u,boolean[] used,int sisa) {
        if (sisa==0) return m[u][0];
        double best=Double.POSITIVE_INFINITY;
        for (int j=1; j<m.length; j++) if (!used[j]) {
            used[j]=true; best=Math.min(best,m[u][j]+brute(m,j,used,sisa-1)); used[j]=false;
        }
        return best;
    }
    private static double biaya(double[][] m,int[] tur) {
        double total=0;
        for (int j=1; j<tur.length; j++) total+=m[tur[j-1]][tur[j]];
        return total;
    }
    private static void cekTur(Graf g) {
        var kode=List.of("TRI","KLEWER","BUKU","GEDE","CINDERA","BANJAR","KEMBANG");
        double[][] m=matriks(g,pilih(g,kode)).waktu();
        double opt=brute(m,0,new boolean[m.length],6);
        Hasil h=tur(g,kode,0,1);
        sama(opt,h.rute().get(0).detik()); sama(opt,2351.5494324115493);
        sama(h.rute().get(1).detik(),2674.659128138502);
        Random rng=new Random(2026);
        for (int n=2; n<=9; n++) {
            double[][] acak=new double[n][n];
            for (int i=0; i<n; i++) for (int j=0; j<n; j++) if (i!=j) acak[i][j]=1+rng.nextInt(50);
            double best=brute(acak,0,new boolean[n],n-1);
            sama(biaya(acak,heldKarp(acak)),best);
            cek(biaya(acak,tetangga(acak))>=best,"Greedy di bawah optimum");
        }
    }
    private static void cekAB(Map<String,Graf> semua) {
        var last=new HashMap<String,Double>();
        for (Graf g:semua.values()) for (String k:g.lokasi().keySet()) {
            if (k.equals("RS")) continue;
            var h=ab(g,List.of("RS",k),0,1);
            double detik=h.rute().get(0).detik();
            for (Rute r:h.rute()) sama(detik,r.detik());
            cek(detik+1e-7>=last.getOrDefault(k,0.0),"Kenaikan kepadatan");
            last.put(k,detik);
        }
        sama(last.get("GEDE"),575.9642198851528);
    }
    private static void invalid(Graf g) {
        for (var codes:List.of(List.of("TRI","TRI"),List.of("GEDE"),List.of("RS","KODELAIN"))) {
            boolean rejected=false;
            try { pilih(g,codes); } catch (IllegalArgumentException e) { rejected=true; }
            cek(rejected,"Masukan salah harus ditolak");
        }
    }
    private static void layout(Container c) {
        c.doLayout();
        for (Component x:c.getComponents()) if (x instanceof Container child) layout(child);
    }
    private static void gambar(Desktop ui,Path path) throws Exception {
        if (path==null) return;
        layout(ui);
        BufferedImage pic=new BufferedImage(ui.getWidth(),ui.getHeight(),BufferedImage.TYPE_INT_RGB);
        var pen=pic.createGraphics(); ui.printAll(pen); pen.dispose();
        Files.createDirectories(path.toAbsolutePath().getParent());
        ImageIO.write(pic,"PNG",path.toFile());
    }
    private static void ui(Map<String,Graf> semua,Path foto) throws Exception {
        var done=new CountDownLatch(1);
        var awal=ab(semua.get("padat"),List.of("RS","GEDE"),2,5);
        final Desktop[] ref=new Desktop[1];
        SwingUtilities.invokeAndWait(() -> {
            Desktop.tema();
            var panel=new Desktop(semua,awal); ref[0]=panel;
            panel.setSize(1080,700); layout(panel);
            cek(panel.tabel.getRowCount()==3 && panel.simpan.isEnabled(),"Hasil awal desktop");
            panel.mode.setSelectedIndex(1);
            cek(!panel.simpan.isEnabled() && panel.tabel.getRowCount()==0,"Hasil lama telah dibersihkan");
            cek(!panel.pelanggan.get("TRI").isEnabled(),"Depot tidak boleh dipilih sebagai pelanggan");
            panel.simpan.addPropertyChangeListener("enabled",e -> { if (Boolean.TRUE.equals(e.getNewValue())) done.countDown(); });
            panel.hitung.doClick();
        });
        cek(done.await(15,TimeUnit.SECONDS),"Perhitungan latar tidak selesai");
        SwingUtilities.invokeAndWait(() -> {
            var panel=ref[0];
            cek(panel.tabel.getRowCount()==2 && panel.tabel.getValueAt(0,1).equals("39,19"),"Tur di desktop");
            panel.tabel.setRowSelectionInterval(1,1);
            cek(panel.tabel.getValueAt(1,1).equals("44,58"),"Tur pembanding");
            panel.peta.perbesar(1.25,120,140); panel.peta.pas();
            panel.tabel.setRowSelectionInterval(0,0);
            try { gambar(panel,foto); } catch (Exception e) { throw new RuntimeException(e); }
            panel.kondisi.setSelectedItem("lancar");
            cek(!panel.simpan.isEnabled(),"Perubahan skenario membatalkan ekspor hasil lama");
        });
    }
    public static void main(String[] args) throws Exception {
        var map=Jaringan.muat();
        cekGraf(map); floyd(); cekAB(map); cekTur(map.get("padat")); invalid(map.get("padat"));
        ui(map,args.length==0 ? null : Path.of(args[0]));
        System.out.println("Lulus: graf OSM, konsistensi A*, Floyd-Warshall, tiga skenario, tur eksak vs enumerasi, validasi masukan, dan alur desktop.");
    }
}

