/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package EXPERIMENTOS;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CargadorGeoJsonRed {

    private static final double RADIO_TIERRA_M = 6371000.0;

    private static class ParCoord {
        final double lon;
        final double lat;

        ParCoord(double lon, double lat) {
            this.lon = lon;
            this.lat = lat;
        }
    }

    private static class TramoBruto {
        final int u;
        final int v;
        final double peso;
        final String nombreCalle;
        final String tipoVia;
        final String distrito;

        TramoBruto(int u, int v, double peso, String nombreCalle, String tipoVia, String distrito) {
            this.u = u;
            this.v = v;
            this.peso = peso;
            this.nombreCalle = nombreCalle;
            this.tipoVia = tipoVia;
            this.distrito = distrito;
        }
    }

    public Grafos cargarComponentePrincipal(String rutaGeoJson) throws IOException {
        return cargarComponentePrincipal(rutaGeoJson, "Ayabaca");
    }

    public Grafos cargarComponentePrincipal(String rutaGeoJson, String distritoPorDefecto) throws IOException {
        String contenido = Files.readString(Paths.get(rutaGeoJson));

        Pattern bloqueCoords = Pattern.compile("\"coordinates\"\\s*:\\s*\\[(.*?)\\]\\s*\\}", Pattern.DOTALL);
        Matcher matcherBloque = bloqueCoords.matcher(contenido);

        Pattern parNum = Pattern.compile("\\[\\s*(-?\\d+(?:\\.\\d+)?)\\s*,\\s*(-?\\d+(?:\\.\\d+)?)\\s*\\]");
        Pattern patronName = Pattern.compile("\"name\"\\s*:\\s*\"([^\"]+)\"");
        Pattern patronRef = Pattern.compile("\"ref\"\\s*:\\s*\"([^\"]+)\"");
        Pattern patronHighway = Pattern.compile("\"highway\"\\s*:\\s*\"([^\"]+)\"");

        Map<String, Integer> indicePorCoord = new HashMap<>();
        List<ParCoord> listaCoords = new ArrayList<>();
        List<TramoBruto> tramos = new ArrayList<>();

        int ultimoFin = 0;

        while (matcherBloque.find()) {
            int inicioBloque = matcherBloque.start();
            String ventanaPrevia = contenido.substring(ultimoFin, inicioBloque);
            ultimoFin = matcherBloque.end();

            String nombreCalle = extraerValor(patronName, ventanaPrevia);
            String refVia = extraerValor(patronRef, ventanaPrevia);
            String tipoVia = extraerValor(patronHighway, ventanaPrevia);

            if (nombreCalle == null || nombreCalle.isBlank()) {
                nombreCalle = (refVia != null && !refVia.isBlank()) ? refVia : "Sin nombre";
            }
            if (tipoVia == null || tipoVia.isBlank()) {
                tipoVia = "via";
            }

            String rawCoords = matcherBloque.group(1);
            Matcher mPar = parNum.matcher(rawCoords);
            List<Integer> nodosLinea = new ArrayList<>();

            while (mPar.find()) {
                double lon = Double.parseDouble(mPar.group(1));
                double lat = Double.parseDouble(mPar.group(2));
                String clave = lon + "," + lat;

                Integer idx = indicePorCoord.get(clave);
                if (idx == null) {
                    idx = listaCoords.size();
                    indicePorCoord.put(clave, idx);
                    listaCoords.add(new ParCoord(lon, lat));
                }
                nodosLinea.add(idx);
            }

            for (int i = 0; i < nodosLinea.size() - 1; i++) {
                int u = nodosLinea.get(i);
                int v = nodosLinea.get(i + 1);
                if (u != v) {
                    ParCoord c1 = listaCoords.get(u);
                    ParCoord c2 = listaCoords.get(v);
                    double dist = haversineMetros(c1.lon, c1.lat, c2.lon, c2.lat);
                    tramos.add(new TramoBruto(u, v, dist, nombreCalle, tipoVia, distritoPorDefecto));
                }
            }
        }

        int n = listaCoords.size();
        List<List<Integer>> adj = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            adj.add(new ArrayList<>());
        }
        for (TramoBruto t : tramos) {
            adj.get(t.u).add(t.v);
            adj.get(t.v).add(t.u);
        }

        int[] compId = new int[n];
        for (int i = 0; i < n; i++) {
            compId[i] = -1;
        }

        int mejorComp = -1;
        int mejorTam = 0;
        int compActual = 0;

        for (int i = 0; i < n; i++) {
            if (compId[i] != -1) {
                continue;
            }
            List<Integer> cola = new ArrayList<>();
            cola.add(i);
            compId[i] = compActual;

            int cabeza = 0;
            while (cabeza < cola.size()) {
                int actual = cola.get(cabeza++);
                for (int vec : adj.get(actual)) {
                    if (compId[vec] == -1) {
                        compId[vec] = compActual;
                        cola.add(vec);
                    }
                }
            }

            if (cola.size() > mejorTam) {
                mejorTam = cola.size();
                mejorComp = compActual;
            }
            compActual++;
        }

        Map<Integer, Vertice> mapaVertices = new LinkedHashMap<>();
        Grafos subgrafo = new Grafos();
        int nuevoId = 1;

        for (int i = 0; i < n; i++) {
            if (compId[i] == mejorComp) {
                ParCoord pc = listaCoords.get(i);
                Vertice vert = new Vertice(nuevoId++, pc.lon, pc.lat);
                mapaVertices.put(i, vert);
                subgrafo.agregarVertice(vert);
            }
        }

        for (TramoBruto t : tramos) {
            if (compId[t.u] == mejorComp && compId[t.v] == mejorComp) {
                Vertice vu = mapaVertices.get(t.u);
                Vertice vv = mapaVertices.get(t.v);
                subgrafo.getAristas().add(new Arista(vu, vv, t.peso, t.nombreCalle, t.tipoVia, t.distrito));
            }
        }

        return subgrafo;
    }

    private String extraerValor(Pattern patron, String texto) {
        Matcher m = patron.matcher(texto);
        String ultimo = null;
        while (m.find()) {
            ultimo = m.group(1);
        }
        return ultimo;
    }

    public static double haversineMetros(double lon1, double lat1, double lon2, double lat2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double rLat1 = Math.toRadians(lat1);
        double rLat2 = Math.toRadians(lat2);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(rLat1) * Math.cos(rLat2)
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return RADIO_TIERRA_M * c;
    }
}
