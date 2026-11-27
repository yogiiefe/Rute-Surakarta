package solo;

import java.awt.*;
import java.io.File;
import java.nio.file.Path;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.*;
import static solo.Jaringan.*;
import static solo.Studi.*;

final class Desktop extends JPanel {
    private static final Locale ID=Locale.forLanguageTag("id-ID");
    private static final Color PUTIH=new Color(0xFCFCF8);
    private final Map<String,Graf> semua;
    final JComboBox<String> mode=new JComboBox<>(new String[]{"Ambulans · A ke B","Kurir UMKM · tur tertutup"});
    final JComboBox<String> kondisi=new JComboBox<>(new String[]{"lancar","sedang","padat"});
    final JComboBox<Lokasi> asal,tujuan;
    final Map<String,JCheckBox> pelanggan=new LinkedHashMap<>();
    final JButton hitung=new JButton("Hitung dan bandingkan"), simpan=new JButton("Ekspor GeoJSON");
    final JTable tabel=new JTable();
    final Peta peta;
    final JLabel status=new JLabel(), labelAsal=new JLabel("Titik berangkat");
    private final JLabel judulPeta=new JLabel();
    private final JTextArea rincian=new JTextArea();
    private final CardLayout kartu=new CardLayout();
    private final JPanel pilihan=new JPanel(kartu);
    private Hasil hasil;
    private int revisi;
    private boolean aturMode;

    Desktop(Map<String,Graf> semua,Hasil awal) {
        super(new BorderLayout());
        this.semua=semua;
        Graf g=semua.get("padat");
        Lokasi[] lokasi=g.lokasi().values().toArray(Lokasi[]::new);
        asal=new JComboBox<>(lokasi); tujuan=new JComboBox<>(lokasi);
        kondisi.setSelectedItem("padat"); asal.setSelectedItem(g.lokasi().get("RS")); tujuan.setSelectedItem(g.lokasi().get("GEDE"));
        peta=new Peta(g);
        JPanel header=new JPanel(new BorderLayout());
        header.setBackground(Peta.TINTA); header.setBorder(new EmptyBorder(14,22,14,22));
        JLabel title=new JLabel("Rute Surakarta");
        title.setFont(new Font("Serif",Font.BOLD,30)); title.setForeground(PUTIH); header.add(title,BorderLayout.WEST);
        JLabel area=new JLabel("Pusat kota   ·   "+String.format(ID,"%,d simpul   /   %,d busur",g.titik().length,g.jumlahBusur()));
        area.setForeground(new Color(0xD2E8DC)); header.add(area,BorderLayout.EAST); add(header,BorderLayout.NORTH);
        JPanel sidebar=new JPanel(new BorderLayout(0,8)); sidebar.setBackground(PUTIH);
        sidebar.setBorder(new EmptyBorder(14,14,14,14)); sidebar.setPreferredSize(new Dimension(282,0));
        JPanel form=vertikal(); sidebar.add(form,BorderLayout.NORTH);
        field(form,new JLabel("Jenis perjalanan"),mode);
        field(form,new JLabel("Kepadatan simulasi"),kondisi);
        field(form,labelAsal,asal);
        JPanel satu=vertikal(); field(satu,new JLabel("Tujuan"),tujuan);
        JPanel daftar=vertikal(), banyak=new JPanel(new BorderLayout(0,5)); banyak.setOpaque(false);
        banyak.add(new JLabel("Pelanggan yang dikunjungi"),BorderLayout.NORTH);
        Set<String> contoh=Set.of("KLEWER","BUKU","GEDE","CINDERA","BANJAR","KEMBANG");
        for (Lokasi l:lokasi) {
            JCheckBox cb=new JCheckBox(l.nama(),contoh.contains(l.kode()));
            cb.setOpaque(false); cb.addActionListener(e -> kotor()); pelanggan.put(l.kode(),cb);
            daftar.add(cb);
        }
        var scrollDaftar=new JScrollPane(daftar); scrollDaftar.setBorder(null); scrollDaftar.getViewport().setBackground(PUTIH);
        scrollDaftar.getVerticalScrollBar().setUnitIncrement(20); banyak.add(scrollDaftar,BorderLayout.CENTER);
        pilihan.setOpaque(false); pilihan.add(satu,"ab"); pilihan.add(banyak,"tur");
        sidebar.add(pilihan,BorderLayout.CENTER);
        hitung.setBackground(Peta.HIJAU); hitung.setForeground(Color.WHITE);
        hitung.setFont(new Font("SansSerif",Font.BOLD,13)); hitung.setOpaque(true);
        JPanel aksi=new JPanel(new BorderLayout(0,6)); aksi.setOpaque(false);
        aksi.add(hitung,BorderLayout.NORTH); aksi.add(status,BorderLayout.SOUTH); sidebar.add(aksi,BorderLayout.SOUTH);
        scrollKartu(false);
        add(sidebar,BorderLayout.WEST);

        JPanel right=new JPanel(new BorderLayout(0,7)); right.setBackground(Color.WHITE); right.setBorder(new EmptyBorder(10,14,10,14));
        JPanel toolbar=new JPanel(new BorderLayout()); toolbar.setOpaque(false);
        judulPeta.setFont(new Font("SansSerif",Font.BOLD,15)); toolbar.add(judulPeta,BorderLayout.WEST);
        JPanel nav=new JPanel(new FlowLayout(FlowLayout.RIGHT,3,0)); nav.setOpaque(false);
        for (String t:List.of("−","+","Pas peta")) {
            JButton btn=new JButton(t); btn.setToolTipText(t.equals("−") ? "Perkecil" : t.equals("+") ? "Perbesar" : "Tampilkan seluruh rute");
            btn.addActionListener(e -> {
                if (t.equals("Pas peta")) peta.pas();
                else peta.perbesar(t.equals("+") ? 1.35 : 1/1.35,peta.getWidth()/2.0,peta.getHeight()/2.0);
            }); nav.add(btn);
        }
        toolbar.add(nav,BorderLayout.EAST); right.add(toolbar,BorderLayout.NORTH); right.add(peta,BorderLayout.CENTER);
        JPanel bawah=new JPanel(new BorderLayout(0,4)); bawah.setOpaque(false);
        JLabel sumber=new JLabel("© OpenStreetMap contributors · ODbL   |   Gulir untuk memperbesar, tarik untuk menggeser.");
        sumber.setFont(new Font("SansSerif",Font.PLAIN,11)); bawah.add(sumber,BorderLayout.NORTH);
        tabel.setFillsViewportHeight(true); tabel.setRowHeight(23); tabel.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabel.setSelectionBackground(new Color(0xD8EDE4)); tabel.setSelectionForeground(Peta.TINTA);
        tabel.getTableHeader().setReorderingAllowed(false);
        tabel.setPreferredScrollableViewportSize(new Dimension(490,70));
        tabel.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) lihatBaris(); });
        var scrollTabel=new JScrollPane(tabel); scrollTabel.setColumnHeaderView(tabel.getTableHeader());
        bawah.add(scrollTabel,BorderLayout.CENTER);
        JPanel catatan=new JPanel(new BorderLayout(8,2)); catatan.setOpaque(false);
        rincian.setEditable(false); rincian.setLineWrap(true); rincian.setWrapStyleWord(true); rincian.setRows(2);
        rincian.setFont(new Font("SansSerif",Font.PLAIN,12)); rincian.setBackground(Color.WHITE);
        var detailScroll=new JScrollPane(rincian); detailScroll.setBorder(null);
        catatan.add(detailScroll,BorderLayout.CENTER); catatan.add(simpan,BorderLayout.EAST);
        bawah.add(catatan,BorderLayout.SOUTH); right.add(bawah,BorderLayout.SOUTH); add(right,BorderLayout.CENTER);

        mode.addActionListener(e -> {
            aturMode=true;
            boolean tur=mode.getSelectedIndex()==1;
            asal.setSelectedItem(g.lokasi().get(tur ? "TRI":"RS")); labelAsal.setText(tur ? "Depot berangkat dan kembali":"Titik berangkat");
            scrollKartu(tur); aturPelanggan(); aturMode=false; kotor();
        });
        asal.addActionListener(e -> { aturPelanggan(); kotor(); });
        tujuan.addActionListener(e -> kotor()); kondisi.addActionListener(e -> kotor());
        hitung.addActionListener(e -> jalankan()); simpan.addActionListener(e -> simpan());
        tampil(awal);
    }
    private static JPanel vertikal() {
        JPanel p=new JPanel(); p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS)); p.setOpaque(false); return p;
    }
    private static void field(JPanel p,JLabel title,JComponent c) {
        title.setAlignmentX(LEFT_ALIGNMENT); c.setAlignmentX(LEFT_ALIGNMENT);
        title.setMaximumSize(new Dimension(Integer.MAX_VALUE,22));
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE,29)); p.add(title); p.add(Box.createVerticalStrut(4));
        p.add(c); p.add(Box.createVerticalStrut(12));
    }
    private void scrollKartu(boolean tur) {
        kartu.show(pilihan,tur ? "tur":"ab");
        pilihan.revalidate();
    }
    private void aturPelanggan() {
        String kode=((Lokasi)asal.getSelectedItem()).kode();
        pelanggan.forEach((k,cb) -> {
            cb.setEnabled(!kode.equals(k));
            if (kode.equals(k)) cb.setSelected(false);
        });
    }
    private void bersihkan() {
        hasil=null; tabel.setModel(new DefaultTableModel()); peta.atur(null); simpan.setEnabled(false);
        rincian.setText(""); judulPeta.setText("Jaringan jalan");
    }
    private void kotor() {
        if (aturMode) return;
        revisi++; bersihkan(); hitung.setEnabled(true); status.setText("Siap menghitung pilihan baru.");
    }
    private void jalankan() {
        boolean tur=mode.getSelectedIndex()==1;
        var kode=new ArrayList<String>(); kode.add(((Lokasi)asal.getSelectedItem()).kode());
        if (tur) pelanggan.forEach((k,cb) -> { if (cb.isSelected() && cb.isEnabled()) kode.add(k); });
        else kode.add(((Lokasi)tujuan.getSelectedItem()).kode());
        Graf graph=semua.get((String)kondisi.getSelectedItem());
        try { pilih(graph,kode); }
        catch (IllegalArgumentException ex) { status.setText(ex.getMessage()); return; }
        int saatIni=++revisi;
        bersihkan(); hitung.setEnabled(false); status.setText("Menghitung rute…");
        new SwingWorker<Hasil,Void>() {
            protected Hasil doInBackground() { return tur ? Studi.tur(graph,kode,2,5) : Studi.ab(graph,kode,2,5); }
            protected void done() {
                if (saatIni!=revisi) return;
                hitung.setEnabled(true);
                try { tampil(get()); }
                catch (Exception ex) { status.setText("Perhitungan gagal."); JOptionPane.showMessageDialog(Desktop.this,ex.toString()); }
            }
        }.execute();
    }
    private void tampil(Hasil h) {
        hasil=h; peta.atur(h); simpan.setEnabled(true);
        var cols=h.tur() ? new String[]{"Algoritma","Menit","km","Selisih (%)","Solver (µs)"}
                        : new String[]{"Algoritma","Menit","km","Simpul","Cek busur","Cari (ms)"};
        var model=new DefaultTableModel(cols,0) { public boolean isCellEditable(int r,int c) { return false; } };
        for (Rute r:h.rute()) {
            var row=new ArrayList<Object>(List.of(r.metode(),fmt(r.detik()/60,2),fmt(r.meter()/1000,2)));
            if (h.tur()) row.add(fmt(r.gap(),2)); else { row.add(r.simpul()); row.add(r.cek()); }
            row.add(h.tur() ? fmt(r.medianMs()*1000,2) : fmt(r.medianMs(),3)); model.addRow(row.toArray());
        }
        tabel.setModel(model); tabel.getColumnModel().getColumn(0).setPreferredWidth(135);
        var angka=new DefaultTableCellRenderer(); angka.setHorizontalAlignment(SwingConstants.RIGHT);
        for (int j=1; j<model.getColumnCount(); j++) tabel.getColumnModel().getColumn(j).setCellRenderer(angka);
        tabel.setRowSelectionInterval(0,0); lihatBaris();
        status.setText(h.tur() ? "Matriks bersama "+fmt(h.matriksMs(),2)+" ms" : "Median dari 5 pengukuran.");
    }
    private void lihatBaris() {
        int i=tabel.getSelectedRow(); if (hasil==null || i<0 || i>=hasil.rute().size()) return;
        Rute r=hasil.rute().get(i); peta.pilih(i);
        judulPeta.setText(r.metode()+"  ·  "+hasil.graf().skenario());
        rincian.setText(r.urutan().stream().map(Lokasi::nama).collect(java.util.stream.Collectors.joining("  →  ")));
        rincian.setCaretPosition(0);
    }
    private void simpan() {
        if (hasil==null) return;
        var dlg=new JFileChooser(); dlg.setSelectedFile(new File(hasil.tur() ? "tur-surakarta.geojson":"rute-surakarta.geojson"));
        if (dlg.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION) return;
        File f=dlg.getSelectedFile();
        if (f.exists() && JOptionPane.showConfirmDialog(this,"Timpa berkas yang sudah ada?","Ekspor GeoJSON",
                JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION) return;
        try { ekspor(hasil,f.toPath()); status.setText("GeoJSON tersimpan."); }
        catch (Exception ex) { JOptionPane.showMessageDialog(this,ex.getMessage(),"Ekspor gagal",JOptionPane.ERROR_MESSAGE); }
    }
    static String fmt(double x,int n) { return String.format(ID,"%."+n+"f",x); }
    static void tema() {
        try {
            UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
            UIManager.put("control",PUTIH);
            UIManager.put("nimbusSelectionBackground",new Color(0xD4E7DD));
            UIManager.put("nimbusSelectedText",Peta.TINTA);
            UIManager.put("nimbusFocus",new Color(0x67A69A));
            UIManager.put("defaultFont",new Font("SansSerif",Font.PLAIN,13));
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException e) {
            // Tampilan bawaan Swing tetap mendukung seluruh kontrol.
        }
    }
    static void buka(Map<String,Graf> semua) {
        Hasil awal=Studi.ab(semua.get("padat"),List.of("RS","GEDE"),2,5);
        SwingUtilities.invokeLater(() -> {
            tema();
            JFrame f=new JFrame("Rute Surakarta"); f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.setContentPane(new Desktop(semua,awal)); f.setSize(1090,750); f.setMinimumSize(new Dimension(830,590));
            f.setLocationRelativeTo(null); f.setVisible(true);
        });
    }
}

