package nominas;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/*
- Pide datos al usuario, lanza SubApProcFT y luego SubApGenFT, y corta si el generador falla.
- Parámetros: teclado (System.in). Salida: 0 ok, -1 error.
 */
public class App {

    // Lee datos, valida y ejecuta los procesos; recibe args, sale con código de estado.
    public static void main(String[] args) {
        try (Scanner sc = new Scanner(System.in, StandardCharsets.UTF_8)) {
            System.out.print("Nombre del fichero de transferencias [transfer_data]: ");
            String nombre = sc.nextLine();

            if (nombre.isBlank()) {
                nombre = Constantes.NOMBRE_POR_DEFECTO;
            }

            System.out.print("Ruta del fichero [./]: ");
            String ruta = sc.nextLine();

            if (ruta.isBlank()) {
                ruta = Constantes.RUTA_POR_DEFECTO;
            }

            System.out.print("Número de transferencias: ");
            int cantidad = Integer.parseInt(sc.nextLine().trim());

            System.out.print("Número de hilos: ");
            int numeroHilos = Integer.parseInt(sc.nextLine().trim());

            if (cantidad <= 0 || numeroHilos <= 0) {
                System.err.println("El número de transferencias y el de hilos deben ser mayores que cero.");
                System.exit(Constantes.ERROR_PROCESADOR);
            }

            int resultado = ejecutarProcesos(ruta, nombre, cantidad, numeroHilos);
            System.exit(resultado);

        } catch (NumberFormatException e) {
            System.err.println("La cantidad de transferencias y la de hilos deben ser números enteros.");
            System.exit(Constantes.ERROR_PROCESADOR);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Se ha interrumpido la ejecución del programa principal.");
            System.exit(Constantes.ERROR_PROCESADOR);
        }
    }

    // Lanza ambos subprocesos y lee salida del procesador; recibe ruta, nombre, cantidad e hilos, devuelve código.
    private static int ejecutarProcesos(String ruta, String nombre, int cantidad,
            int numeroHilos) throws InterruptedException {

        String java = new File(System.getProperty("java.home"), "bin/java").getPath();
        String clases = System.getProperty("java.class.path");

        Process procesador = null;
        Process generador = null;

        try {
            // Arranco primero el procesador para que espere a que esté listo el fichero.
            ProcessBuilder pbProcesador = new ProcessBuilder(
                    java,
                    "-Dfile.encoding=UTF-8",
                    "-Dsun.stdout.encoding=UTF-8",
                    "-Dsun.stderr.encoding=UTF-8",
                    "-Dstdout.encoding=UTF-8",
                    "-Dstderr.encoding=UTF-8",
                    "-cp", clases, "nominas.SubApProcFT",
                    ruta, nombre, String.valueOf(cantidad), String.valueOf(numeroHilos));

            pbProcesador.redirectErrorStream(true);
            procesador = pbProcesador.start();

            try {
                ProcessBuilder pbGenerador = new ProcessBuilder(
                        java,
                        "-Dfile.encoding=UTF-8",
                        "-Dsun.stdout.encoding=UTF-8",
                        "-Dsun.stderr.encoding=UTF-8",
                        "-Dstdout.encoding=UTF-8",
                        "-Dstderr.encoding=UTF-8",
                        "-cp", clases, "nominas.SubApGenFT");

                pbGenerador.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                pbGenerador.redirectError(ProcessBuilder.Redirect.INHERIT);
                generador = pbGenerador.start();

                try (BufferedWriter entrada = new BufferedWriter(new OutputStreamWriter(
                        generador.getOutputStream(), StandardCharsets.UTF_8))) {

                    entrada.write(ruta);
                    entrada.newLine();
                    entrada.write(nombre);
                    entrada.newLine();
                    entrada.write(String.valueOf(cantidad));
                    entrada.newLine();
                    entrada.flush();
                }

                int resultadoGenerador = generador.waitFor();

                if (resultadoGenerador != Constantes.CORRECTO) {
                    System.err.println("Error al generar el fichero de transferencias. Código: "
                            + resultadoGenerador);
                    return Constantes.ERROR_PROCESADOR;
                }

            } catch (IOException e) {
                System.err.println("Error de comunicación con el generador: " + e.getMessage());
                return Constantes.ERROR_PROCESADOR;
            }

            try (BufferedReader salida = new BufferedReader(new InputStreamReader(
                    procesador.getInputStream(), StandardCharsets.UTF_8))) {

                String linea;
                while ((linea = salida.readLine()) != null) {
                    System.out.println(linea);
                }
            }

            int resultadoProcesador = procesador.waitFor();

            if (resultadoProcesador != Constantes.CORRECTO) {
                System.err.println("Ha fallado el procesamiento del fichero de transferencias.");
                return Constantes.ERROR_PROCESADOR;
            }

            return Constantes.CORRECTO;

        } catch (IOException e) {
            System.err.println("Error de comunicación con el procesador: " + e.getMessage());
            return Constantes.ERROR_PROCESADOR;

        } finally {
            // Mato procesos que sigan vivos si hay error o fallo del generador.
            if (procesador != null && procesador.isAlive()) {
                procesador.destroyForcibly();
                procesador.waitFor();
            }

            if (generador != null && generador.isAlive()) {
                generador.destroyForcibly();
                generador.waitFor();
            }
        }
    }
}