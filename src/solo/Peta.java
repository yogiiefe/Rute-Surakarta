package solo;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;
import javax.swing.*;
import static solo.Jaringan.*;
import static solo.Studi.*;

final class Peta extends JPanel {
    static final Color HIJAU=new Color(0x006B60), JINGGA=new Color(0xAC501C), TINTA=new Color(0x17382F);
    private final Graf graf;
    private final double[] x,y;
    private final Path2D lokal=new Path2D.Double(), utama=new Path2D.Double();
    private Hasil hasil;
    private int pilihan;
    private double cx,cy,lebar,tinggi,zoom=1,geserX,geserY;
    private Point awalGeser;
    Peta(Graf g) {
        graf=g;
        x=new double[g.titik().length]; y=new double[x.length];
        for (int i=0; i<x.length; i++) {
            Titik p=g.titik()[i];
            x[i]=(p.lon()-110.82)*111195*Math.cos(Math.toRadians(-7.568));
            y[i]=-(p.lat()+7.568)*111195;
        }
        var dilukis=new HashSet<Long>();
        for (int u=0; u<x.length; u++) for (Busur e:g.keluar()[u]) {
            int v=e.ke();
            long k=((long)Math.min(u,v)<<32)|Math.max(u,v);
            if (dilukis.add(k)) {
                Path2D path=e.utama() ? utama : lokal;
                path.moveTo(x[u],y[u]); path.lineTo(x[v],y[v]);
            }
        }
        setPreferredSize(new Dimension(630,380));
        setMinimumSize(new Dimension(220,155));
        setBackground(new Color(0xF2F2E9));
        setToolTipText("");
        var mouse=new MouseAdapter() {
            public void mousePressed(MouseEvent e) { awalGeser=e.getPoint(); setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR)); }
            public void mouseReleased(MouseEvent e) { awalGeser=null; setCursor(Cursor.getDefaultCursor()); }
            public void mouseDragged(MouseEvent e) {
                if (awalGeser==null) return;
                geserX+=e.getX()-awalGeser.x; geserY+=e.getY()-awalGeser.y;
                awalGeser=e.getPoint(); repaint();
            }
            public void mouseWheelMoved(MouseWheelEvent e) { perbesar(Math.pow(1.22,-e.getPreciseWheelRotation()),e.getX(),e.getY()); }
            public void mouseClicked(MouseEvent e) { if (e.getClickCount()==2) pas(); }
        };
        addMouseListener(mouse); addMouseMotionListener(mouse); addMouseWheelListener(mouse);
        atur(null);
    }
    void atur(Hasil h) { hasil=h; pilihan=0; pas(); }
    void pilih(int i) { pilihan=i; repaint(); }
    void pas() {
        double minX=Double.POSITIVE_INFINITY,minY=minX,maxX=-minX,maxY=-minY;
        BitSet masuk=new BitSet(x.length);
        if (hasil==null) masuk.set(0,x.length);
        else for (Rute r:hasil.rute()) for (int i:r.jalan()) masuk.set(i);
        for (int i=masuk.nextSetBit(0); i>=0; i=masuk.nextSetBit(i+1)) {
            minX=Math.min(minX,x[i]); maxX=Math.max(maxX,x[i]); minY=Math.min(minY,y[i]); maxY=Math.max(maxY,y[i]);
        }
        cx=(minX+maxX)/2; cy=(minY+maxY)/2;
        lebar=Math.max(180,maxX-minX); tinggi=Math.max(170,maxY-minY);
        zoom=1; geserX=0; geserY=0; repaint();
    }
    private double skala() { return Math.max(.005,Math.min((getWidth()-110.0)/lebar,(getHeight()-90.0)/tinggi))*zoom; }
    private double sx(int i) { return getWidth()/2.0+geserX+(x[i]-cx)*skala(); }
    private double sy(int i) { return getHeight()/2.0+geserY+(y[i]-cy)*skala(); }
    void perbesar(double faktor,double px,double py) {
        double baru=Math.max(.5,Math.min(12,zoom*faktor)),r=baru/zoom;
        geserX=(px-getWidth()/2.0)*(1-r)+geserX*r;
        geserY=(py-getHeight()/2.0)*(1-r)+geserY*r;
        zoom=baru; repaint();
    }
    @Override public String getToolTipText(MouseEvent e) {
        for (Lokasi l:graf.lokasi().values())
            if (Point2D.distance(e.getX(),e.getY(),sx(l.simpul()),sy(l.simpul()))<12) return l.nama()+" ("+l.kode()+")";
        return null;
    }
    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D p=(Graphics2D)graphics.create();
        p.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        AffineTransform world=new AffineTransform();
        world.translate(getWidth()/2.0+geserX,getHeight()/2.0+geserY);
        world.scale(skala(),skala()); world.translate(-cx,-cy);
        p.setStroke(new BasicStroke(1)); p.setColor(new Color(0xCBD1C7)); p.draw(world.createTransformedShape(lokal));
        p.setStroke(new BasicStroke(2.4f)); p.setColor(new Color(0xB3BDB0)); p.draw(world.createTransformedShape(utama));
        if (hasil!=null) lukisRute(p,hasil.rute().get(pilihan));
        int m=250;
        while (m*skala()>getWidth()/4.0 && m>5) m/=2;
        int length=(int)(m*skala());
        p.setColor(new Color(255,255,250,235)); p.fillRoundRect(12,getHeight()-43,length+22,33,8,8);
        p.setColor(TINTA); p.setFont(new Font("SansSerif",Font.PLAIN,11));
        p.drawString(m+" m",22,getHeight()-28); p.setStroke(new BasicStroke(2));
        p.drawLine(22,getHeight()-19,22+length,getHeight()-19);
        p.setFont(new Font("SansSerif",Font.BOLD,12)); p.drawString("U ↑",getWidth()-34,24);
        p.dispose();
    }
    private void lukisRute(Graphics2D p,Rute r) {
        Path2D path=new Path2D.Double();
        int first=r.jalan().get(0); path.moveTo(sx(first),sy(first));
        for (int v:r.jalan()) path.lineTo(sx(v),sy(v));
        p.setColor(Color.WHITE); p.setStroke(new BasicStroke(6,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND)); p.draw(path);
        p.setColor(r.metode().equals("Nearest Neighbor") ? JINGGA : HIJAU);
        p.setStroke(new BasicStroke(3.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND)); p.draw(path);
        int count=hasil.tur() ? r.urutan().size()-1 : 2;
        for (int j=0; j<count; j++) {
            int u=r.urutan().get(j).simpul(), px=(int)sx(u),py=(int)sy(u);
            String label=hasil.tur() ? (j==0 ? "D" : String.valueOf(j)) : (j==0 ? "A" : "B");
            p.setColor(Color.WHITE); p.fillOval(px-12,py-12,24,24);
            p.setColor(TINTA); p.fillOval(px-10,py-10,20,20); p.setColor(Color.WHITE);
            p.setFont(new Font("SansSerif",Font.BOLD,11));
            p.drawString(label,px-p.getFontMetrics().stringWidth(label)/2,py+4);
        }
    }
}

