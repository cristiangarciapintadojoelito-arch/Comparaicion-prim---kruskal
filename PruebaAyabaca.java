/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

package EXPERIMENTOS;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PruebaAyabaca {

    public static void main(String[] args) throws IOException {
        Path ruta = resolverRutaGeoJson("ayabaca.geojson.txt");
        if (ruta == null) {
            System.err.println("No se encontro ayabaca.geojson.txt. Colocalo en la raiz del proyecto.");
            return;
        }

        CargadorGeoJsonRed cargador = new CargadorGeoJsonRed();
        Grafos grafoAyabaca = cargador.cargarComponentePrincipal(ruta.toString(), "Ayabaca");

        int numVertices = grafoAyabaca.getVertices().size();
        int numAristas = grafoAyabaca.getAristas().size();

        System.out.println("====================================================");
        System.out.println("CASO REAL: AYABACA (COMPONENTE CONEXA PRINCIPAL)");
        System.out.println("Archivo:  " + ruta.toAbsolutePath());
        System.out.println("Vertices: " + numVertices);
        System.out.println("Aristas:  " + numAristas);
        System.out.println("====================================================");

        imprimirResumenRed(grafoAyabaca);

        AlgoritmoPrim prim = new AlgoritmoPrim();
        AlgoritmoKruskal kruskal = new AlgoritmoKruskal();
        AlgoritmoBoruvka boruvka = new AlgoritmoBoruvka();
        ValidarArbo validador = new ValidarArbo();

        long t0 = System.nanoTime();
        List<Arista> mstPrim = prim.ejecutar(grafoAyabaca);
        long t1 = System.nanoTime();

        long t2 = System.nanoTime();
        List<Arista> mstKruskal = kruskal.ejecutar(grafoAyabaca);
        long t3 = System.nanoTime();

        long t4 = System.nanoTime();
        List<Arista> mstBoruvka = boruvka.ejecutar(grafoAyabaca);
        long t5 = System.nanoTime();

        double pesoPrim = MAIN.calcularPeso(mstPrim);
        double pesoKruskal = MAIN.calcularPeso(mstKruskal);
        double pesoBoruvka = MAIN.calcularPeso(mstBoruvka);

        double msPrim = (t1 - t0) / 1_000_000.0;
        double msKruskal = (t3 - t2) / 1_000_000.0;
        double msBoruvka = (t5 - t4) / 1_000_000.0;

        boolean okPrim = validador.validar(grafoAyabaca, mstPrim);
        boolean okKruskal = validador.validar(grafoAyabaca, mstKruskal);
        boolean okBoruvka = validador.validar(grafoAyabaca, mstBoruvka);

        System.out.println("----------------------------------------------------");
        System.out.println("COMPARATIVA DE ALGORITMOS MST");
        System.out.printf("Prim     -> peso: %.2f m (%.3f km) | aristas: %d | tiempo: %.3f ms | valido: %b%n",
                pesoPrim, pesoPrim / 1000.0, mstPrim.size(), msPrim, okPrim);
        System.out.printf("Kruskal  -> peso: %.2f m (%.3f km) | aristas: %d | tiempo: %.3f ms | valido: %b%n",
                pesoKruskal, pesoKruskal / 1000.0, mstKruskal.size(), msKruskal, okKruskal);
        System.out.printf("Boruvka  -> peso: %.2f m (%.3f km) | aristas: %d | tiempo: %.3f ms | valido: %b%n",
                pesoBoruvka, pesoBoruvka / 1000.0, mstBoruvka.size(), msBoruvka, okBoruvka);
        System.out.println("----------------------------------------------------");

        VisorGrafoSwing.mostrar(
                "Grafo y MST - Componente Principal Ayabaca (V=" + numVertices + ")",
                grafoAyabaca,
                mstBoruvka,
                "Ayabaca"
        );
    }

    private static void imprimirResumenRed(Grafos grafo) {
        Map<String, Double> metrosPorCalle = new HashMap<>();
        Map<String, Integer> conteoPorTipo = new HashMap<>();
        int conNombre = 0;

        for (Arista a : grafo.getAristas()) {
            String calle = a.getNombreCalle();
            String tipo = a.getTipoVia();

            conteoPorTipo.put(tipo, conteoPorTipo.getOrDefault(tipo, 0) + 1);

            if (calle != null && !calle.isBlank() && !"Sin nombre".equalsIgnoreCase(calle)) {
                conNombre++;
                metrosPorCalle.put(calle, metrosPorCalle.getOrDefault(calle, 0.0) + a.getPeso());
            }
        }

        System.out.println("----------------------------------------------------");
        System.out.println("RESUMEN VIAL DEL GRAFO");
        System.out.println("Aristas con nombre/ref: " + conNombre + " de " + grafo.getAristas().size());
        System.out.println("Calles/vias unicas con nombre: " + metrosPorCalle.size());
        System.out.println("Tramos por tipo (highway): " + conteoPorTipo);

        var topCalles = new ArrayList<>(metrosPorCalle.entrySet());
        topCalles.sort((e1, e2) -> Double.compare(e2.getValue(), e1.getValue()));

        System.out.println("Top 10 vias por longitud acumulada:");
        int limite = Math.min(10, topCalles.size());
        for (int i = 0; i < limite; i++) {
            var item = topCalles.get(i);
            System.out.printf("  %2d. %-30s -> %.2f m (%.3f km)%n",
                    i + 1, item.getKey(), item.getValue(), item.getValue() / 1000.0);
        }
        System.out.println("----------------------------------------------------");
    }

    private static Path resolverRutaGeoJson(String nombreArchivo) {
        Path[] candidatas = {
            Paths.get(nombreArchivo),
            Paths.get("src", nombreArchivo),
            Paths.get("datos", nombreArchivo),
            Paths.get("data", nombreArchivo)
        };
        for (Path p : candidatas) {
            if (Files.exists(p)) {
                return p;
            }
        }
        return null;
    }
}