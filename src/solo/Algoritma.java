package solo;

import java.util.*;
import static solo.Jaringan.*;

final class Algoritma {
    static final List<String> AB = List.of("Dijkstra","A*","Bellman-Ford");
    static final List<String> TUR = List.of("Held-Karp","Nearest Neighbor");

    record Pencarian(double[] biaya, int[] induk, int simpul, long pemeriksaan) {
        List<Integer> lintasan(int asal,int akhir) {
            if (!Double.isFinite(biaya[akhir])) throw new IllegalArgumentException("Tujuan tidak terjangkau.");
            List<Integer> jalan = new ArrayList<>();
            for (int i=akhir; ; i=induk[i]) {
                jalan.add(i);
                if (i==asal) break;
                if (induk[i]<0 || jalan.size()>biaya.length) throw new IllegalStateException("Rantai induk tidak valid.");
            }
            Collections.reverse(jalan);
            return jalan;
        }
    }
    private record Entri(int simpul, double g, double f) {}
    static Pencarian cari(Graf graph, int asal, int akhir, String metode) {
        int n=graph.titik().length;
        double[] biaya=new double[n];
        int[] induk=new int[n];
        Arrays.fill(biaya,Double.POSITIVE_INFINITY);
        Arrays.fill(induk,-1);
        biaya[asal]=0;
        if (metode.equals("Bellman-Ford")) return relaksasi(graph,biaya,induk);
        boolean heuristik=metode.equals("A*");
        if (!heuristik && !metode.equals("Dijkstra")) throw new IllegalArgumentException("Metode tidak dikenal.");
        PriorityQueue<Entri> q=new PriorityQueue<>(Comparator.comparingDouble(Entri::f)
                .thenComparingDouble(Entri::g).thenComparingInt(Entri::simpul));
        q.add(new Entri(asal,0,0));
        int simpul=0;
        long cek=0;
        while (!q.isEmpty()) {
            Entri e=q.remove();
            int u=e.simpul;
            if (e.g!=biaya[u]) continue;
            if (u==akhir) break;
            simpul++;
            for (Busur edge:graph.keluar()[u]) {
                cek++;
                int v=edge.ke();
                double baru=e.g+edge.detik();
                if (baru>=biaya[v]) continue;
                biaya[v]=baru;
                induk[v]=u;
                double h=heuristik ? graph.titik()[v].jarak(graph.titik()[akhir])/graph.vmax() : 0;
                q.add(new Entri(v,baru,baru+h));
            }
        }
        return new Pencarian(biaya,induk,simpul,cek);
    }
    private static Pencarian relaksasi(Graf g, double[] biaya, int[] induk) {
        boolean[] pernah=new boolean[biaya.length];
        int unik=0;
        long cek=0;
        for (int putaran=1; putaran<biaya.length; putaran++) {
            boolean berubah=false;
            for (int u=0; u<biaya.length; u++) {
                if (!Double.isFinite(biaya[u])) continue;
                if (!pernah[u]) { unik++; pernah[u]=true; }
                for (Busur e:g.keluar()[u]) {
                    cek++;
                    double baru=biaya[u]+e.detik();
                    if (baru<biaya[e.ke()]) {
                        biaya[e.ke()]=baru;
                        induk[e.ke()]=u;
                        berubah=true;
                    }
                }
            }
            if (!berubah) break;
        }
        return new Pencarian(biaya,induk,unik,cek);
    }

    record Matriks(double[][] waktu, Pencarian[] pohon, int[] simpul) {}
    static Matriks matriks(Graf graf, List<Lokasi> lokasi) {
        int[] ids=lokasi.stream().mapToInt(Lokasi::simpul).toArray();
        double[][] waktu=new double[ids.length][ids.length];
        Pencarian[] p=new Pencarian[ids.length];
        for (int i=0; i<ids.length; i++) {
            p[i]=cari(graf,ids[i],-1,"Dijkstra");
            for (int j=0; j<ids.length; j++) {
                waktu[i][j]=p[i].biaya[ids[j]];
                if (!Double.isFinite(waktu[i][j])) throw new IllegalArgumentException("Pasangan lokasi tidak terjangkau.");
            }
        }
        return new Matriks(waktu,p,ids);
    }

    static int[] tetangga(double[][] waktu) {
        int n=waktu.length;
        boolean[] selesai=new boolean[n];
        selesai[0]=true;
        int[] tur=new int[n+1];
        for (int i=1; i<n; i++) {
            int u=tur[i-1], terdekat=-1;
            for (int v=1; v<n; v++) {
                if (!selesai[v] && (terdekat<0 || waktu[u][v]<waktu[u][terdekat])) terdekat=v;
            }
            tur[i]=terdekat;
            selesai[terdekat]=true;
        }
        return tur;
    }

    static int[] heldKarp(double[][] waktu) {
        int k=waktu.length-1;
        if (k==0) return new int[]{0,0};
        int penuh=(1<<k)-1;
        // Indeks (mask * k + j) menyimpan keadaan yang berakhir pada pelanggan j.
        double[] dp=new double[(penuh+1)*k];
        int[] induk=new int[dp.length];
        Arrays.fill(dp,Double.POSITIVE_INFINITY);
        for (int j=0; j<k; j++) dp[(1<<j)*k+j]=waktu[0][j+1];
        for (int mask=1; mask<=penuh; mask++) {
            for (int bits=mask; bits!=0; bits&=bits-1) {
                int j=Integer.numberOfTrailingZeros(bits);
                int sisa=mask^(1<<j);
                if (sisa==0) continue;
                int state=mask*k+j;
                for (int asal=sisa; asal!=0; asal&=asal-1) {
                    int i=Integer.numberOfTrailingZeros(asal);
                    double baru=dp[sisa*k+i]+waktu[i+1][j+1];
                    if (baru<dp[state]) { dp[state]=baru; induk[state]=i; }
                }
            }
        }
        int akhir=0;
        for (int j=1; j<k; j++)
            if (dp[penuh*k+j]+waktu[j+1][0]<dp[penuh*k+akhir]+waktu[akhir+1][0]) akhir=j;
        int[] tur=new int[k+2];
        for (int pos=k, mask=penuh; pos>=1; pos--) {
            tur[pos]=akhir+1;
            int sebelum=induk[mask*k+akhir];
            mask^=1<<akhir;
            akhir=sebelum;
        }
        return tur;
    }
}

