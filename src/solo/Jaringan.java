package solo;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPInputStream;
import javax.xml.stream.*;

final class Jaringan {
    record Titik(double lat, double lon) {
        double jarak(Titik b) {
            double dLat = Math.toRadians(b.lat - lat), dLon = Math.toRadians(b.lon - lon);
            double h = Math.pow(Math.sin(dLat/2), 2) + Math.cos(Math.toRadians(lat))
                    * Math.cos(Math.toRadians(b.lat)) * Math.pow(Math.sin(dLon/2), 2);
            return 12_742_000 * Math.asin(Math.sqrt(Math.min(1, h)));
        }
    }
    record Lokasi(String kode, String nama, int simpul, double snap, Titik acuan) {
        public String toString() { return nama; }
    }
    record Busur(int ke, double detik, double meter, boolean utama) {}
    record Graf(Titik[] titik, Busur[][] keluar, double vmax, Map<String,Lokasi> lokasi, String skenario) {
        int jumlahBusur() { return Arrays.stream(keluar).mapToInt(row -> row.length).sum(); }
        Busur busur(int u, int v) {
            for (Busur e : keluar[u]) if (e.ke == v) return e;
            throw new IllegalStateException("Ruas hilang dari lintasan.");
        }
    }
    static final List<String> SKENARIO = List.of("lancar","sedang","padat");
    private record Way(long id, List<Long> refs, Map<String,String> tags) {}
    private record Ruas(long u, long v, double kmh, boolean utama) {}
    private record Spesifikasi(String kode, String nama, Titik acuan) {}

    static InputStream data(String nama) throws IOException {
        InputStream in = Jaringan.class.getResourceAsStream("/data/" + nama);
        if (in == null) throw new FileNotFoundException("Data tidak tersedia: " + nama);
        return in;
    }
    static List<String[]> tabel(String nama) throws IOException {
        try (var r = new BufferedReader(new InputStreamReader(data(nama), StandardCharsets.UTF_8))) {
            return r.lines().skip(1).filter(s -> !s.isBlank()).map(s -> s.split("\t")).toList();
        }
    }
    private static String attr(XMLStreamReader r, String k) { return r.getAttributeValue(null,k); }
    private static String pertama(Map<String,String> t, String... keys) {
        for (String key : keys) if (t.containsKey(key)) return t.get(key);
        return "";
    }
    private static boolean boleh(Map<String,String> t) {
        String akses = pertama(t,"motorcar","motor_vehicle","vehicle","access");
        if (!akses.isEmpty()) return Set.of("yes","permissive","designated","official").contains(akses);
        return !Set.of("wall","fence","bollard","block","cycle_barrier").contains(t.getOrDefault("barrier",""));
    }
    private static final class Osm {
        final Map<Long,Titik> nodes = new HashMap<>();
        final Set<Long> terlarang = new HashSet<>();
        final Map<Long,Way> ways = new TreeMap<>();
    }
    private static Osm bacaOsm() throws Exception {
        Osm osm = new Osm();
        XMLInputFactory f = XMLInputFactory.newFactory();
        f.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        f.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        try (var in = new GZIPInputStream(data("surakarta.osm.gz"))) {
            XMLStreamReader r = f.createXMLStreamReader(in);
            Map<String,String> tags = null;
            List<Long> refs = null;
            long id = -1;
            while (r.hasNext()) {
                int event = r.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    switch (r.getLocalName()) {
                        case "node" -> {
                            id = Long.parseLong(attr(r,"id"));
                            osm.nodes.put(id, new Titik(Double.parseDouble(attr(r,"lat")),Double.parseDouble(attr(r,"lon"))));
                            tags = new HashMap<>();
                        }
                        case "way" -> {
                            id = Long.parseLong(attr(r,"id"));
                            refs = new ArrayList<>();
                            tags = new HashMap<>();
                        }
                        case "nd" -> { if (refs != null) refs.add(Long.parseLong(attr(r,"ref"))); }
                        case "tag" -> { if (tags != null) tags.put(attr(r,"k"),attr(r,"v")); }
                    }
                } else if (event == XMLStreamConstants.END_ELEMENT) {
                    if (r.getLocalName().equals("node")) {
                        if (!boleh(tags)) osm.terlarang.add(id);
                        tags = null;
                    } else if (r.getLocalName().equals("way")) {
                        osm.ways.put(id,new Way(id,refs,tags));
                        tags = null;
                        refs = null;
                    }
                }
            }
            r.close();
        }
        return osm;
    }
    private static List<Spesifikasi> lokasi(Osm osm) throws IOException {
        List<Spesifikasi> daftar = new ArrayList<>();
        for (String[] row : tabel("lokasi.tsv")) {
            long id = Long.parseLong(row[3]);
            Titik p;
            if (row[2].equals("node")) p = osm.nodes.get(id);
            else {
                var unik = new LinkedHashSet<>(osm.ways.get(id).refs);
                double lat = 0, lon = 0;
                for (long i : unik) { lat += osm.nodes.get(i).lat; lon += osm.nodes.get(i).lon; }
                p = new Titik(lat/unik.size(),lon/unik.size());
            }
            daftar.add(new Spesifikasi(row[0],row[1],p));
        }
        return daftar;
    }
    private static double[] angka(String s) {
        return Arrays.stream(s.split(",")).mapToDouble(Double::parseDouble).toArray();
    }
    private static List<Ruas> ruas(Osm osm, Properties model) {
        double[] b = angka(model.getProperty("bbox"));
        Set<Long> aktif = new HashSet<>();
        osm.nodes.forEach((id,p) -> {
            if (p.lon>=b[0] && p.lon<=b[2] && p.lat>=b[1] && p.lat<=b[3] && !osm.terlarang.contains(id)) aktif.add(id);
        });
        List<Ruas> hasil = new ArrayList<>();
        for (Way way : osm.ways.values()) {
            var t = way.tags;
            String k = t.getOrDefault("highway","");
            if (!Set.of("primary","primary_link","secondary","secondary_link","tertiary","unclassified","residential","living_street").contains(k)
                    || !boleh(t) || "yes".equals(t.get("area"))) continue;
            double kmh = Double.parseDouble(model.getProperty(k));
            String batas = t.getOrDefault("maxspeed","");
            if (batas.matches("[1-9][0-9]*")) kmh = Math.min(kmh,Double.parseDouble(batas));
            boolean utama = k.startsWith("primary") || k.startsWith("secondary") || k.startsWith("tertiary");
            String arah = pertama(t,"oneway:motorcar","oneway:motor_vehicle","oneway");
            if (arah.isEmpty()) arah = "roundabout".equals(t.get("junction")) ? "yes" : "no";
            boolean maju = Set.of("yes","1","true","no","0","false").contains(arah);
            boolean balik = Set.of("-1","no","0","false").contains(arah);
            for (int i=1; i<way.refs.size(); i++) {
                long u = way.refs.get(i-1), v = way.refs.get(i);
                if (!aktif.contains(u) || !aktif.contains(v) || osm.nodes.get(u).equals(osm.nodes.get(v))) continue;
                if (maju) hasil.add(new Ruas(u,v,kmh,utama));
                if (balik) hasil.add(new Ruas(v,u,kmh,utama));
            }
        }
        return hasil;
    }
    private static long terdekat(Titik p, Set<Long> ids, Osm osm) {
        return ids.stream().min(Comparator.<Long>comparingDouble(i -> p.jarak(osm.nodes.get(i)))
                .thenComparingLong(i -> i)).orElseThrow();
    }
    private static Set<Long> jangkau(Map<Long,List<Long>> adj, long asal) {
        Set<Long> lihat = new HashSet<>();
        Deque<Long> antri = new ArrayDeque<>();
        lihat.add(asal); antri.add(asal);
        while (!antri.isEmpty()) {
            for (long v : adj.getOrDefault(antri.remove(),List.of())) if (lihat.add(v)) antri.add(v);
        }
        return lihat;
    }
    static Map<String,Graf> muat() throws Exception {
        Properties model = new Properties();
        try (var in = data("model.properties")) { model.load(in); }
        Osm osm = bacaOsm();
        var tempat = lokasi(osm);
        var jalan = ruas(osm,model);
        Map<Long,List<Long>> keluar = new HashMap<>(), masuk = new HashMap<>();
        for (Ruas e : jalan) {
            keluar.computeIfAbsent(e.u,i -> new ArrayList<>()).add(e.v);
            masuk.computeIfAbsent(e.v,i -> new ArrayList<>()).add(e.u);
        }
        Set<Long> kandidat = new HashSet<>(keluar.keySet());
        kandidat.retainAll(masuk.keySet());
        Titik depanPasar = tempat.stream().filter(p -> p.kode.equals("TRI")).findFirst().orElseThrow().acuan;
        long depot = terdekat(depanPasar,kandidat,osm);
        Set<Long> scc = jangkau(keluar,depot);
        scc.retainAll(jangkau(masuk,depot));
        Map<Long,Integer> index = new HashMap<>();
        Titik[] titik = new Titik[scc.size()];
        for (long i : new TreeSet<>(scc)) {
            int j = index.size(); index.put(i,j); titik[j] = osm.nodes.get(i);
        }
        Map<String,Lokasi> lokasi = new LinkedHashMap<>();
        for (var s : tempat) {
            long i = terdekat(s.acuan,scc,osm);
            lokasi.put(s.kode,new Lokasi(s.kode,s.nama,index.get(i),s.acuan.jarak(osm.nodes.get(i)),s.acuan));
        }
        List<Titik> pusat = Arrays.stream(model.getProperty("pusat.pasar").split(",")).map(k -> lokasi.get(k).acuan).toList();
        double radius = Double.parseDouble(model.getProperty("radius.pasar.m"));
        Map<String,Graf> hasil = new LinkedHashMap<>();
        for (String nama : SKENARIO) {
            double[] faktor = angka(model.getProperty(nama));
            double vmax = 0;
            List<Map<Integer,Busur>> adj = new ArrayList<>();
            for (int u=0; u<titik.length; u++) adj.add(new TreeMap<>());
            for (Ruas e : jalan) {
                if (!scc.contains(e.u) || !scc.contains(e.v)) continue;
                int u = index.get(e.u), v = index.get(e.v);
                Titik a = titik[u], b = titik[v];
                Titik tengah = new Titik((a.lat+b.lat)/2,(a.lon+b.lon)/2);
                boolean dekat = pusat.stream().anyMatch(p -> p.jarak(tengah)<=radius);
                double speed = e.kmh / (3.6 * faktor[e.utama ? 0 : 1] * (dekat ? faktor[2] : 1));
                if (!Double.isFinite(speed) || speed <= 0) throw new IllegalArgumentException("Periksa kecepatan model.");
                double m = a.jarak(b);
                Busur edge = new Busur(v,m/speed,m,e.utama);
                adj.get(u).merge(v,edge,(lama,baru) -> lama.detik <= baru.detik ? lama : baru);
                vmax = Math.max(vmax,speed);
            }
            Busur[][] array = adj.stream().map(row -> row.values().toArray(Busur[]::new)).toArray(Busur[][]::new);
            hasil.put(nama,new Graf(titik,array,vmax,Collections.unmodifiableMap(lokasi),nama));
        }
        return hasil;
    }
}

