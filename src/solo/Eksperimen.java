package solo;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import static solo.Jaringan.*;
import static solo.Studi.*;

final class Eksperimen {
    static final int PEMANASAN=5, ULANG=15;
    private static void row(BufferedWriter out,Object... values) throws IOException {
        List<String> fields=new ArrayList<>();
        for (Object v:values) {
            String s=String.valueOf(v);
            if (s.contains(",") || s.contains("\"") || s.contains("\n"))
                s="\""+s.replace("\"","\"\"")+"\"";
            fields.add(s);
        }
        out.write(String.join(",",fields)); out.newLine();
    }
    private static void mentah(BufferedWriter out,String jenis,String kasus,String skenario,Rute r) throws IOException {
        for (int j=0; j<r.sampelNs().length; j++)
            row(out,jenis,kasus,skenario,r.metode(),j+1,r.sampelNs()[j]/1e6);
    }
    private static String sha(String nama) throws Exception {
        try (var in=Jaringan.data(nama)) {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(in.readAllBytes()));
        }
    }
    static void jalankan(Map<String,Graf> graph,Path dir) throws Exception {
        Files.createDirectories(dir);
        var kasus=Jaringan.tabel("kasus.tsv");
        try (var ab=Files.newBufferedWriter(dir.resolve("satu_tujuan.csv"));
             var tur=Files.newBufferedWriter(dir.resolve("multi_tujuan.csv"));
             var raw=Files.newBufferedWriter(dir.resolve("pengukuran_mentah.csv"))) {
            row(ab,"skenario","asal","tujuan","algoritma","detik_rute","meter_rute","simpul_diperiksa","pemeriksaan_busur","median_ms");
            row(tur,"skenario","seed","pelanggan","algoritma","daftar","urutan","detik_rute","meter_rute","gap_persen","median_solver_ms","matriks_ms");
            row(raw,"jenis","kasus","skenario","algoritma","ulangan","waktu_ms");
            for (String nama:Jaringan.SKENARIO) {
                Graf g=graph.get(nama);
                for (String tujuan:g.lokasi().keySet()) {
                    if (tujuan.equals("RS") || tujuan.equals("TRI")) continue;
                    Hasil h=Studi.ab(g,List.of("RS",tujuan),PEMANASAN,ULANG);
                    for (Rute r:h.rute()) {
                        row(ab,nama,"RS",tujuan,r.metode(),r.detik(),r.meter(),r.simpul(),r.cek(),r.medianMs());
                        mentah(raw,"AB","RS-"+tujuan,nama,r);
                    }
                    if (tujuan.equals("GEDE")) Studi.ekspor(h,dir.resolve("ab_"+nama+".geojson"));
                }
                for (var contoh:kasus) {
                    List<String> pool=List.of(contoh[1].split(" "));
                    for (int k:new int[]{4,6,8,10}) {
                        var kode=new ArrayList<>(List.of("TRI"));
                        kode.addAll(pool.subList(0,k));
                        Hasil h=Studi.tur(g,kode,PEMANASAN,ULANG);
                        for (Rute r:h.rute()) {
                            row(tur,nama,contoh[0],k,r.metode(),String.join(" ",kode),r.kodeUrutan(),r.detik(),r.meter(),
                                    r.gap(),r.medianMs(),h.matriksMs());
                            mentah(raw,"TSP",contoh[0]+"-"+k,nama,r);
                        }
                        if (nama.equals("padat") && contoh[0].equals("11") && k==6)
                            Studi.ekspor(h,dir.resolve("contoh_tur.geojson"));
                    }
                }
            }
        }
        Graf g=graph.get("padat");
        var info=new LinkedHashMap<String,String>();
        info.put("utc",Instant.now().toString());
        info.put("java",System.getProperty("java.runtime.version"));
        info.put("vm",System.getProperty("java.vm.name"));
        info.put("platform",System.getProperty("os.name")+" "+System.getProperty("os.version")+" "+System.getProperty("os.arch"));
        info.put("prosesor",System.getenv().getOrDefault("PROCESSOR_IDENTIFIER",System.getProperty("os.arch")));
        for (String s:List.of("surakarta.osm.gz","model.properties","kasus.tsv","lokasi.tsv")) info.put("sha256_"+s,sha(s));
        String entries=info.entrySet().stream().map(e -> kutip(e.getKey())+":"+kutip(e.getValue())).collect(Collectors.joining(",\n"));
        Files.writeString(dir.resolve("lingkungan.json"),"{\n"+entries+",\n\"simpul\":"+g.titik().length+
                ",\"busur\":"+g.jumlahBusur()+",\"pemanasan\":"+PEMANASAN+",\"ulangan\":"+ULANG+"\n}\n",StandardCharsets.UTF_8);
    }
}

