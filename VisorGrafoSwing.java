/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package EXPERIMENTOS;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

public class VisorGrafoSwing extends JPanel {

    private final Grafos grafo;
    private final List<Arista> mst;
    private final String distrito;
    private final JLabel lblInfo;
    private final Map<Vertice, List<Arista>> adyacencia = new HashMap<>();

    private Vertice puntoSeleccionado = null;
    private List<Arista> aristasIncidentes = new ArrayList<>();
    private String resumenCalles = "Sin nombre";
    private String centroPoblado = "Ayabaca";
    private int gradoPunto = 0;
    private double longPromedioM = 0.0;
    private double longTotalM = 0.0;

    private double minX, maxX, maxY, escalaBase;
    private double zoom = 1.0;
    private double offsetX = 0.0;
    private double offsetY = 0.0;
    private int ultimoMouseX = -1;
    private int ultimoMouseY = -1;
    private boolean arrastrando = false;
    private final int margen = 40;

    public VisorGrafoSwing(Grafos grafo, List<Arista> mst, String distrito, JLabel lblInfo) {
        this.grafo = grafo;
        this.mst = mst;
        this.distrito = (distrito == null || distrito.isBlank()) ? "Ayabaca" : distrito;
        this.centroPoblado = this.distrito;
        this.lblInfo = lblInfo;
        setBackground(new Color(11, 19, 43));

        construirAdyacencia();
        configurarEventosMouse();
    }

    private void construirAdyacencia() {
        if (grafo == null || grafo.getAristas() == null) {
            return;
        }
        for (Arista a : grafo.getAristas()) {
            adyacencia.computeIfAbsent(a.getOrigen(), k -> new ArrayList<>()).add(a);
            adyacencia.computeIfAbsent(a.getDestino(), k -> new ArrayList<>()).add(a);
        }
    }

    private void configurarEventosMouse() {
        MouseAdapter adaptador = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                ultimoMouseX = e.getX();
                ultimoMouseY = e.getY();
                arrastrando = SwingUtilities.isRightMouseButton(e) || SwingUtilities.isMiddleMouseButton(e);
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (arrastrando && ultimoMouseX >= 0 && ultimoMouseY >= 0) {
                    offsetX += (e.getX() - ultimoMouseX);
                    offsetY += (e.getY() - ultimoMouseY);
                    ultimoMouseX = e.getX();
                    ultimoMouseY = e.getY();
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                arrastrando = false;
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }
                Vertice cercano = buscarVerticeCercano(e.getX(), e.getY(), 14.0);
                if (cercano != null) {
                    seleccionarVertice(cercano);
                    repaint();
                }
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                double factor = (e.getWheelRotation() < 0) ? 1.2 : (1.0 / 1.2);
                double nuevoZoom = Math.max(0.5, Math.min(25.0, zoom * factor));
                double ratio = nuevoZoom / zoom;

                offsetX = e.getX() - ratio * (e.getX() - offsetX);
                offsetY = e.getY() - ratio * (e.getY() - offsetY);
                zoom = nuevoZoom;
                repaint();
            }
        };

        addMouseListener(adaptador);
        addMouseMotionListener(adaptador);
        addMouseWheelListener(adaptador);
    }

    private void seleccionarVertice(Vertice v) {
        this.puntoSeleccionado = v;
        List<Arista> incidentes = adyacencia.getOrDefault(v, List.of());
        this.aristasIncidentes = incidentes;
        this.gradoPunto = incidentes.size();

        Set<String> callesUnicas = new LinkedHashSet<>();
        double suma = 0.0;
        String cp = distrito;

        for (Arista a : incidentes) {
            suma += a.getPeso();
            String calle = a.getNombreCalle();
            if (calle != null && !calle.isBlank() && !"Sin nombre".equalsIgnoreCase(calle)) {
                callesUnicas.add(calle);
            }
            if (a.getDistrito() != null && !a.getDistrito().isBlank()) {
                cp = a.getDistrito();
            }
        }

        this.resumenCalles = callesUnicas.isEmpty() ? "Sin nombre" : String.join(" / ", callesUnicas);
        this.centroPoblado = cp;
        this.longTotalM = suma;
        this.longPromedioM = (gradoPunto > 0) ? (suma / gradoPunto) : 0.0;

        actualizarBarraEstado();
    }

    private void actualizarBarraEstado() {
        if (lblInfo == null) {
            return;
        }
        if (puntoSeleccionado != null) {
            lblInfo.setText(String.format(
                    "Punto #%d | Calle(s): %s | Distrito/C.P.: %s | Grado: %d | Long. prom: %.2f m (total: %.2f m)",
                    puntoSeleccionado.getId(),
                    resumenCalles,
                    centroPoblado,
                    gradoPunto,
                    longPromedioM,
                    longTotalM
            ));
        } else {
            lblInfo.setText("Clic izq. en un punto: info y conexiones | Rueda: zoom | Clic der./central y arrastrar: mover");
        }
    }

    private Vertice buscarVerticeCercano(int px, int py, double radioMaxPx) {
        if (grafo == null || grafo.getVertices() == null) {
            return null;
        }
        Vertice mejor = null;
        double mejorDistSq = radioMaxPx * radioMaxPx;

        for (Vertice v : grafo.getVertices()) {
            int vx = mapX(v.getX());
            int vy = mapY(v.getY());
            double dx = vx - px;
            double dy = vy - py;
            double dSq = dx * dx + dy * dy;
            if (dSq <= mejorDistSq) {
                mejorDistSq = dSq;
                mejor = v;
            }
        }
        return mejor;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        List<Vertice> vertices = grafo.getVertices();
        if (vertices == null || vertices.isEmpty()) {
            return;
        }

        minX = Double.POSITIVE_INFINITY;
        maxX = Double.NEGATIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        maxY = Double.NEGATIVE_INFINITY;

        for (Vertice v : vertices) {
            if (v.getX() < minX) minX = v.getX();
            if (v.getX() > maxX) maxX = v.getX();
            if (v.getY() < minY) minY = v.getY();
            if (v.getY() > maxY) maxY = v.getY();
        }

        int anchoDisp = Math.max(1, getWidth() - 2 * margen);
        int altoDisp = Math.max(1, getHeight() - 2 * margen);

        double rangoX = Math.max(1e-9, maxX - minX);
        double rangoY = Math.max(1e-9, maxY - minY);
        escalaBase = Math.min(anchoDisp / rangoX, altoDisp / rangoY);

        // 1. Aristas originales del grafo
        g2.setColor(new Color(148, 163, 184, 65));
        g2.setStroke(new BasicStroke(1.0f));
        for (Arista a : grafo.getAristas()) {
            int x1 = mapX(a.getOrigen().getX());
            int y1 = mapY(a.getOrigen().getY());
            int x2 = mapX(a.getDestino().getX());
            int y2 = mapY(a.getDestino().getY());
            g2.drawLine(x1, y1, x2, y2);
        }

        // 2. MST en verde esmeralda
        if (mst != null) {
            g2.setColor(new Color(16, 185, 129));
            g2.setStroke(new BasicStroke(1.6f));
            for (Arista a : mst) {
                int x1 = mapX(a.getOrigen().getX());
                int y1 = mapY(a.getOrigen().getY());
                int x2 = mapX(a.getDestino().getX());
                int y2 = mapY(a.getDestino().getY());
                g2.drawLine(x1, y1, x2, y2);
            }
        }

        // 3. Aristas conectadas al punto seleccionado
        if (!aristasIncidentes.isEmpty()) {
            g2.setColor(new Color(251, 146, 60));
            g2.setStroke(new BasicStroke(2.6f));
            for (Arista a : aristasIncidentes) {
                int x1 = mapX(a.getOrigen().getX());
                int y1 = mapY(a.getOrigen().getY());
                int x2 = mapX(a.getDestino().getX());
                int y2 = mapY(a.getDestino().getY());
                g2.drawLine(x1, y1, x2, y2);
            }
        }

        // 4. Vértices / puntos
        int tamNodo = (vertices.size() <= 300 || zoom >= 4.0) ? 6 : 2;
        g2.setColor(new Color(226, 232, 240, 180));
        for (Vertice v : vertices) {
            int px = mapX(v.getX());
            int py = mapY(v.getY());
            if (px < -10 || px > getWidth() + 10 || py < -10 || py > getHeight() + 10) {
                continue;
            }
            g2.fillOval(px - tamNodo / 2, py - tamNodo / 2, tamNodo, tamNodo);
        }

        // 5. Punto seleccionado y tarjeta de información
        if (puntoSeleccionado != null) {
            int sx = mapX(puntoSeleccionado.getX());
            int sy = mapY(puntoSeleccionado.getY());

            g2.setColor(new Color(250, 204, 21));
            g2.setStroke(new BasicStroke(2.2f));
            g2.drawOval(sx - 8, sy - 8, 16, 16);
            g2.fillOval(sx - 4, sy - 4, 8, 8);

            dibujarTarjetaPunto(g2, sx, sy);
        }
    }

    private void dibujarTarjetaPunto(Graphics2D g2, int px, int py) {
        String linea1 = "Calle: " + resumenCalles;
        String linea2 = "Distrito / C.P.: " + centroPoblado;
        String linea3 = String.format("Grado: %d  |  Prom: %.1f m  |  Total: %.1f m",
                gradoPunto, longPromedioM, longTotalM);

        Font fBold = new Font("SansSerif", Font.BOLD, 11);
        Font fReg = new Font("SansSerif", Font.PLAIN, 11);

        g2.setFont(fBold);
        int w1 = g2.getFontMetrics().stringWidth(linea1);
        g2.setFont(fReg);
        int w2 = g2.getFontMetrics().stringWidth(linea2);
        int w3 = g2.getFontMetrics().stringWidth(linea3);

        int ancho = Math.max(w1, Math.max(w2, w3)) + 18;
        int alto = 54;

        int tx = px + 14;
        int ty = py - alto - 6;
        if (tx + ancho > getWidth() - 10) {
            tx = px - ancho - 14;
        }
        if (ty < 10) {
            ty = py + 14;
        }

        g2.setColor(new Color(15, 23, 42, 242));
        g2.fillRoundRect(tx, ty, ancho, alto, 8, 8);
        g2.setColor(new Color(250, 204, 21));
        g2.drawRoundRect(tx, ty, ancho, alto, 8, 8);

        g2.setFont(fBold);
        g2.drawString(linea1, tx + 9, ty + 15);

        g2.setColor(new Color(226, 232, 240));
        g2.setFont(fReg);
        g2.drawString(linea2, tx + 9, ty + 30);

        g2.setColor(new Color(148, 163, 184));
        g2.drawString(linea3, tx + 9, ty + 45);
    }

    private int mapX(double x) {
        double basePx = margen + (x - minX) * escalaBase;
        return (int) Math.round(basePx * zoom + offsetX);
    }

    private int mapY(double y) {
        double basePy = margen + (maxY - y) * escalaBase;
        return (int) Math.round(basePy * zoom + offsetY);
    }

    public static void mostrar(String titulo, Grafos grafo, List<Arista> mst) {
        mostrar(titulo, grafo, mst, "Ayabaca");
    }

    public static void mostrar(String titulo, Grafos grafo, List<Arista> mst, String distrito) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame(titulo);
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.setSize(1000, 750);
            frame.setLocationRelativeTo(null);
            frame.setLayout(new BorderLayout());

            JPanel barraSuperior = new JPanel(new BorderLayout());
            barraSuperior.setBackground(new Color(30, 41, 59));
            barraSuperior.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));

            JLabel lblCabecera = new JLabel("Distrito: " + distrito
                    + "  |  Vértices: " + grafo.getVertices().size()
                    + "  |  Aristas: " + grafo.getAristas().size());
            lblCabecera.setForeground(Color.WHITE);
            lblCabecera.setFont(new Font("SansSerif", Font.BOLD, 12));
            barraSuperior.add(lblCabecera, BorderLayout.WEST);

            JLabel lblInfo = new JLabel("Clic izq. en un punto: info y conexiones | Rueda: zoom | Clic der./central y arrastrar: mover");
            lblInfo.setForeground(new Color(226, 232, 240));
            lblInfo.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));

            VisorGrafoSwing panel = new VisorGrafoSwing(grafo, mst, distrito, lblInfo);

            frame.add(barraSuperior, BorderLayout.NORTH);
            frame.add(panel, BorderLayout.CENTER);
            frame.add(lblInfo, BorderLayout.SOUTH);

            frame.setVisible(true);
        });
    }
}