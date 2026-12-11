package nominas;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/*
 * Espera el fichero sin bloqueo, lo valida y lo procesa en paralelo con ExecutorService.
 * Parámetros: ruta, nombre, cantidad e hilos por args. Salida: 3 ficheros y resumen por consola.
 */
public class SubApProcFT {

    // Valida args y arranca el procesamiento; recibe args, sin retorno.
    public static void main(String[] args) {
        try {
            if (args.length != 4) {
                throw new IllegalArgumentException(
                        "Debes indicar la ruta, el nombre, las transferencias y los hilos.");
            }

            String ruta = args[0];
            String nombre = args[1];
            int cantidad = Integer.parseInt(args[2]);
            int numeroHilos = Integer.parseInt(args[3]);

            if (cantidad <= 0 || numeroHilos <= 0) {
                throw new IllegalArgumentException(
                        "El número de transferencias y el de hilos deben ser mayores que cero.");
            }

            procesar(ruta, nombre, cantidad, numeroHilos);

        } catch (NumberFormatException e) {
            System.err.println("La cantidad de transferencias y la de hilos deben ser enteras.");
            System.exit(Constantes.ERROR_ES);
        } catch (IOException | IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(Constantes.ERROR_ES);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Se ha interrumpido la espera del fichero.");
            System.exit(Constantes.ERROR_ES);
        }
    }

    // Espera el fichero, crea la cuenta y lanza el pool de hilos; recibe ruta, nombre, cantidad e hilos, sin retorno.
    private static void procesar(String ruta, String nombre, int cantidad, int numeroHilos)
            throws IOException, InterruptedException {

        Properties propiedades = new Properties();

        try (FileInputStream entrada =
                new FileInputStream(Constantes.FICHERO_PROPIEDADES)) {
            propiedades.load(entrada);
        }

        File fichero = new File(ruta, nombre);
        String nombreBloqueo = propiedades.getProperty("bloqueo", "transferencias.bloqueo");
        File directorioPadre = fichero.getParentFile();
        File bloqueo = (directorioPadre != null)
                ? new File(directorioPadre, nombreBloqueo)
                : new File(nombreBloqueo);
        String delimitador = propiedades.getProperty("delimitador", ";");

        System.out.println("Esperando a que llegue el fichero de transferencias...");

        // Espero hasta que exista el fichero y ya no exista el bloqueo.
        while (!fichero.exists() || bloqueo.exists()) {
            Thread.sleep(Constantes.ESPERA_SONDEO_MS);
        }

        System.out.println("Ya llegó el fichero de transferencias.");
        List<String> transferencias = leerTransferencias(fichero, delimitador, cantidad);

        int baseCentimos = ThreadLocalRandom.current().nextInt(
                Constantes.SALDO_MINIMO, Constantes.SALDO_MAXIMO + 1);

        long saldoInicialCentimos = (long) baseCentimos * cantidad;
        CuentaBancariaEmpresa cuentaBancariaEmpresa =
                new CuentaBancariaEmpresa(saldoInicialCentimos / 100.0);

        File internas = new File(ruta,
                propiedades.getProperty("internas", "transferencias_internas.txt"));
        File externas = new File(ruta,
                propiedades.getProperty("externas", "transferencias_externas.txt"));
        File sinSaldo = new File(ruta,
                propiedades.getProperty("sinSaldo", "transferencias_sin_saldo.txt"));

        List<ProcesadorTransf> procesadores = new ArrayList<>();

        System.out.println("Procesando el fichero de transferencias...");

        try (PrintWriter pwInternas = new PrintWriter(internas, StandardCharsets.UTF_8);
             PrintWriter pwExternas = new PrintWriter(externas, StandardCharsets.UTF_8);
             PrintWriter pwSinSaldo = new PrintWriter(sinSaldo, StandardCharsets.UTF_8)) {

            ExecutorService executor = Executors.newFixedThreadPool(numeroHilos);
            try {
                for (int i = 0; i < numeroHilos; i++) {
                    ProcesadorTransf procesador = new ProcesadorTransf(
                            transferencias, delimitador, cuentaBancariaEmpresa,
                            pwInternas, pwExternas, pwSinSaldo);

                    procesadores.add(procesador);
                    executor.execute(procesador);
                }
            } finally {
                // Espero a que acaben todos los hilos antes de cerrar los ficheros.
                executor.shutdown();
                while (!executor.isTerminated()) {
                    Thread.sleep(50);
                }
            }

            if (pwInternas.checkError() || pwExternas.checkError() || pwSinSaldo.checkError()) {
                throw new IOException("Error al escribir los ficheros de transferencias.");
            }
        }

        System.out.println("Procesado el fichero de transferencias.");
        mostrarResumen(procesadores, saldoInicialCentimos);
    }

    // Lee y valida formato y cantidad de líneas; recibe fichero, delimitador y cantidad, devuelve lista.
    private static List<String> leerTransferencias(File fichero, String delimitador,
            int cantidad) throws IOException {

        List<String> transferencias = new ArrayList<>();

        Pattern formato = Pattern.compile(
                "[12][0-9]{8}" + Pattern.quote(delimitador) + "[0-9]+\\.[0-9]{2}");

        try (BufferedReader br = new BufferedReader(
                new FileReader(fichero, StandardCharsets.UTF_8))) {

            String linea;

            while ((linea = br.readLine()) != null) {
                if (!formato.matcher(linea).matches()) {
                    int numeroLinea = transferencias.size() + 1;
                    throw new IOException(
                            "El fichero tiene un formato incorrecto en la línea " + numeroLinea);
                }

                transferencias.add(linea);
            }
        }

        if (transferencias.isEmpty()) {
            throw new IOException("El fichero de transferencias está vacío.");
        }

        if (transferencias.size() != cantidad) {
            throw new IOException("Se esperaban " + cantidad + " transferencias y el fichero tiene "
                    + transferencias.size() + ".");
        }

        return transferencias;
    }

    // Imprime resumen por hilo y general; recibe procesadores y saldo inicial en céntimos, sin retorno.
    private static void mostrarResumen(List<ProcesadorTransf> procesadores,
            long saldoInicialCentimos) {

        int totalProcesadas = 0;
        int totalInternas = 0;
        int totalExternas = 0;
        int totalSinSaldo = 0;
        long totalProcesadoCentimos = 0;
        long totalPagadoCentimos = 0;

        for (int i = 0; i < procesadores.size(); i++) {
            ProcesadorTransf p = procesadores.get(i);

            System.out.println();
            System.out.println("Resultados del hilo " + (i + 1));
            System.out.println("Transferencias procesadas: " + p.getTotalProcesadas());
            System.out.println("Internas: " + p.getInternas());
            System.out.println("Externas: " + p.getExternas());
            System.out.println("Sin saldo: " + p.getSinSaldo());
            System.out.printf("Importe procesado: %.2f euros%n", p.getImporteProcesado());
            System.out.printf("Importe pagado: %.2f euros%n", p.getImportePagado());

            totalProcesadas += p.getTotalProcesadas();
            totalInternas += p.getInternas();
            totalExternas += p.getExternas();
            totalSinSaldo += p.getSinSaldo();
            totalProcesadoCentimos += Math.round(p.getImporteProcesado() * 100);
            totalPagadoCentimos += Math.round(p.getImportePagado() * 100);
        }

        long saldoFinalCentimos = saldoInicialCentimos - totalPagadoCentimos;

        System.out.println();
        System.out.println("Resumen del procesamiento general");
        System.out.printf("Saldo inicial: %.2f euros%n", saldoInicialCentimos / 100.0);
        System.out.println("Transferencias procesadas: " + totalProcesadas);
        System.out.println("Transferencias internas: " + totalInternas);
        System.out.println("Transferencias externas: " + totalExternas);
        System.out.println("Transferencias sin saldo: " + totalSinSaldo);
        System.out.println("Transferencias pagadas: " + (totalProcesadas - totalSinSaldo));
        System.out.printf("Importe total procesado: %.2f euros%n", totalProcesadoCentimos / 100.0);
        System.out.printf("Importe total pagado: %.2f euros%n", totalPagadoCentimos / 100.0);
        System.out.printf("Saldo final: %.2f euros%n", saldoFinalCentimos / 100.0);
    }
}