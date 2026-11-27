package solo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import static solo.Jaringan.*;
import static solo.Algoritma.*;

final class Studi {
    record Rute(String metode, List<Integer> jalan, List<Lokasi> urutan, double detik, double meter,
                double gap, int simpul, long cek, long[] sampelNs) {
        double medianMs() {
            long[] sorted=sampelNs.clone();
            Arrays.sort(sorted);
            return (sorted[(sorted.length-1)/2]/2.0 + sorted[sorted.length/2]/2.0)/1e6;
        }
        String kodeUrutan() { return urutan.stream().map(Lokasi::kode).collect(Collectors.joining(" ")); }
    }
    record Hasil(Graf graf,List<Rute> rute,double matriksMs,boolean tur) {}
    private record Ukuran<T>(List<T> nilai,long[][] ns) {}
    private static volatile Object terakhir;

    private static <T> Ukuran<T> ukur(int count,int panas,int ulang,IntFunction<T> solve) {
        if (ulang<1 || panas<0) throw new IllegalArgumentException("Parameter pengukuran tidak valid.");
        var nilai=new ArrayList<T>(Collections.nCopies(count,null));
        long[][] ns=new long[count][ulang];
        for (int putaran=0; putaran<panas+ulang; putaran++) {
            for (int offset=0; offset<count; offset++) {
                int i=(offset+putaran)%count;
                long mula=System.nanoTime();
                T item=solve.apply(i);
                long elapsed=System.nanoTime()-mula;
                terakhir=item; // Konsumsi hasil di luar interval waktu.
                if (putaran>=panas) ns[i][putaran-panas]=elapsed;
                nilai.set(i,item);
            }
        }
        return new Ukuran<>(nilai,ns);
    }
    static void cocok(double a,double b) {
        if (!Double.isFinite(a) || !Double.isFinite(b) || Math.abs(a-b)>1e-7*Math.max(1,Math.abs(b)))
            throw new IllegalStateException("Biaya lintasan tidak konsisten.");
    }
    static List<Lokasi> pilih(Graf graph,List<String> codes) {
        if (codes.size()<2) throw new IllegalArgumentException("Pilih sedikitnya dua lokasi berbeda.");
        var tempat=new ArrayList<Lokasi>();
        var unik=new HashSet<Integer>();
        for (String code:codes) {
            Lokasi p=graph.lokasi().get(code.toUpperCase(Locale.ROOT));
            if (p==null) throw new IllegalArgumentException("Kode lokasi tidak dikenal: "+code);
            if (!unik.add(p.simpul())) throw new IllegalArgumentException("Asal, depot, dan tujuan harus berbeda.");
            tempat.add(p);
        }
        return List.copyOf(tempat);
    }
    private static Rute susun(Graf g,String metode,List<Integer> jalan,List<Lokasi> urutan,double biaya,
                              double optimum,int simpul,long cek,long[] ns) {
        double detik=0,meter=0;
        for (int i=1; i<jalan.size(); i++) {
            Busur e=g.busur(jalan.get(i-1),jalan.get(i));
            detik+=e.detik(); meter+=e.meter();
        }
        cocok(detik,biaya);
        if (biaya<optimum-1e-7) throw new IllegalStateException("Biaya di bawah acuan eksak.");
        return new Rute(metode,List.copyOf(jalan),List.copyOf(urutan),detik,meter,
                Math.max(0,100*(biaya/optimum-1)),simpul,cek,ns);
    }
    static Hasil ab(Graf g,List<String> kode,int panas,int ulang) {
        var lokasi=pilih(g,kode);
        if (lokasi.size()!=2) throw new IllegalArgumentException("Rute A–B memerlukan dua lokasi.");
        int a=lokasi.get(0).simpul(), b=lokasi.get(1).simpul();
        var data=ukur(AB.size(),panas,ulang,i -> cari(g,a,b,AB.get(i)));
        double opt=data.nilai.get(0).biaya()[b];
        var hasil=new ArrayList<Rute>();
        for (int i=0; i<AB.size(); i++) {
            Pencarian p=data.nilai.get(i);
            cocok(p.biaya()[b],opt);
            hasil.add(susun(g,AB.get(i),p.lintasan(a,b),lokasi,p.biaya()[b],opt,p.simpul(),p.pemeriksaan(),data.ns[i]));
        }
        return new Hasil(g,List.copyOf(hasil),0,false);
    }
    static Hasil tur(Graf g,List<String> kode,int panas,int ulang) {
        var lokasi=pilih(g,kode);
        long mulai=System.nanoTime();
        Matriks m=matriks(g,lokasi);
        double ms=(System.nanoTime()-mulai)/1e6;
        var data=ukur(2,panas,ulang,i -> i==0 ? heldKarp(m.waktu()) : tetangga(m.waktu()));
        var hasil=new ArrayList<Rute>();
        double optimum=0;
        for (int i=0; i<2; i++) {
            int[] tur=data.nilai.get(i);
            if (tur.length!=lokasi.size()+1 || tur[0]!=0 || tur[tur.length-1]!=0
                    || Arrays.stream(tur,0,tur.length-1).distinct().count()!=lokasi.size())
                throw new IllegalStateException("Urutan pelanggan tidak valid.");
            var jalan=new ArrayList<Integer>();
            jalan.add(m.simpul()[0]);
            double biaya=0;
            for (int j=1; j<tur.length; j++) {
                int a=tur[j-1],b=tur[j];
                biaya+=m.waktu()[a][b];
                var seg=m.pohon()[a].lintasan(m.simpul()[a],m.simpul()[b]);
                jalan.addAll(seg.subList(1,seg.size()));
            }
            if (i==0) optimum=biaya;
            var urutan=Arrays.stream(tur).mapToObj(lokasi::get).toList();
            hasil.add(susun(g,TUR.get(i),jalan,urutan,biaya,optimum,-1,-1,data.ns[i]));
        }
        return new Hasil(g,List.copyOf(hasil),ms,true);
    }
    static String kutip(String s) {
        return "\""+s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","\\r").replace("\t","\\t")+"\"";
    }
    private static String xy(Titik p) { return "["+p.lon()+","+p.lat()+"]"; }
    static void ekspor(Hasil h,Path file) throws IOException {
        var features=new ArrayList<String>();
        for (Rute r:h.rute) {
            String coords=r.jalan.stream().map(i -> xy(h.graf.titik()[i])).collect(Collectors.joining(","));
            features.add("{\"type\":\"Feature\",\"properties\":{\"algoritma\":"+kutip(r.metode)
                    +",\"skenario\":"+kutip(h.graf.skenario())+",\"urutan\":"+kutip(r.kodeUrutan())+",\"detik\":"+r.detik
                    +",\"meter\":"+r.meter+"},\"geometry\":{\"type\":\"LineString\",\"coordinates\":["+coords+"]}}");
        }
        for (Lokasi p:new LinkedHashSet<>(h.rute.get(0).urutan)) {
            features.add("{\"type\":\"Feature\",\"properties\":{\"kode\":"+kutip(p.kode())+",\"nama\":"+kutip(p.nama())
                    +",\"jarak_snap_m\":"+p.snap()+"},\"geometry\":{\"type\":\"Point\",\"coordinates\":"+xy(h.graf.titik()[p.simpul()])+"}}");
        }
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.writeString(file,"{\"type\":\"FeatureCollection\",\"attribution\":\"© OpenStreetMap contributors, ODbL 1.0\",\"features\":["
                +String.join(",\n",features)+"]}\n",StandardCharsets.UTF_8);
    }
}

