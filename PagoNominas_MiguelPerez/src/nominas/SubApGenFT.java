package nominas;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.Scanner;
import java.util.concurrent.ThreadLocalRandom;

/*
 * Genera el fichero de transferencias usando un fichero de bloqueo mientras escribe.
 * Parámetros: ruta, nombre y cantidad por System.in. Salida: código 0, 1 o 2.
 */
public class SubApGenFT {

    // Espera, simula fallo del 30% y genera el fichero si no existe; recibe args y sale con código.
    public static void main(String[] args) {
        ThreadLocalRandom aleatorio = ThreadLocalRandom.current();

        try {
            int segundos = aleatorio.nextInt(
                    Constantes.ESPERA_MINIMA, Constantes.ESPERA_MAXIMA + 1);
            Thread.sleep(segundos * 1000L);

            int numero = aleatorio.nextInt(
                    Constantes.ALEATORIO_MINIMO, Constantes.ALEATORIO_MAXIMO + 1);

            if (numero <= Constantes.PORCENTAJE_ERROR) {
                System.exit(Constantes.ERROR_GENERACION);
            }

            try (Scanner sc = new Scanner(System.in, StandardCharsets.UTF_8)) {
                String ruta = sc.nextLine();
                String nombre = sc.nextLine();
                int cantidad = Integer.parseInt(sc.nextLine().trim());

                File fichero = new File(ruta, nombre);

                if (!fichero.exists()) {
                    generarFichero(fichero, cantidad, aleatorio);
                }
            }

        } catch (IOException e) {
            e.printStackTrace();
            System.exit(Constantes.ERROR_ES);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.exit(Constantes.ERROR_GENERACION);
        } catch (NumberFormatException e) {
            e.printStackTrace();
            System.exit(Constantes.ERROR_ES);
        }

        System.exit(Constantes.CORRECTO);
    }

    // Crea bloqueo, escribe transferencias y borra bloqueo; recibe fichero, cantidad y random, sin retorno.
    private static void generarFichero(File fichero, int cantidad,
            ThreadLocalRandom aleatorio) throws IOException, InterruptedException {

        Properties propiedades = new Properties();

        try (FileInputStream entrada =
                new FileInputStream(Constantes.FICHERO_PROPIEDADES)) {
            propiedades.load(entrada);
        }

        String delimitador = propiedades.getProperty("delimitador", ";");
        String nombreBloqueo = propiedades.getProperty("bloqueo", "transferencias.bloqueo");
        File directorioPadre = fichero.getParentFile();
        File bloqueo = (directorioPadre != null)
                ? new File(directorioPadre, nombreBloqueo)
                : new File(nombreBloqueo);

        if (directorioPadre != null && !directorioPadre.exists()) {
            directorioPadre.mkdirs();
        }

        // Creo el bloqueo antes para que el procesador no lea el fichero a medias.
        if (!bloqueo.createNewFile()) {
            throw new IOException("Ya existe el fichero de bloqueo: " + bloqueo);
        }

        boolean ficheroCreado = false;

        try {
            ficheroCreado = fichero.createNewFile();

            if (ficheroCreado) {
                try (PrintWriter pw = new PrintWriter(fichero, StandardCharsets.UTF_8)) {
                    for (int i = 0; i < cantidad; i++) {
                        int tipo = aleatorio.nextInt(
                                Constantes.TIPO_MINIMO, Constantes.TIPO_MAXIMO + 1);
                        int cuenta = aleatorio.nextInt(
                                Constantes.CUENTA_MINIMA, Constantes.CUENTA_MAXIMA + 1);
                        String cuentaCompleta = "" + tipo + cuenta;

                        int importeCentimos = aleatorio.nextInt(
                                Constantes.IMPORTE_MINIMO, Constantes.IMPORTE_MAXIMO + 1);

                        int euros = importeCentimos / 100;
                        int centimos = importeCentimos % 100;
                        String decimales = centimos < 10 ? "0" + centimos : "" + centimos;

                        pw.println(cuentaCompleta + delimitador + euros + "." + decimales);

                        if (i + 1 < cantidad) {
                            Thread.sleep(Constantes.TIEMPO_ENTRE_TRANSFERENCIAS);
                        }
                    }

                    if (pw.checkError()) {
                        throw new IOException("Error al escribir el fichero de transferencias.");
                    }
                }
            }
        } catch (IOException | InterruptedException e) {
            // Limpio fichero parcial y bloqueo si algo falla.
            if (ficheroCreado && fichero.exists() && !fichero.delete()) {
                throw new IOException("No se pudo borrar el fichero incompleto: " + fichero, e);
            }

            if (bloqueo.exists() && !bloqueo.delete()) {
                throw new IOException("No se pudo eliminar el bloqueo: " + bloqueo, e);
            }

            throw e;
        }

        if (bloqueo.exists() && !bloqueo.delete()) {
            throw new IOException("No se pudo eliminar el bloqueo: " + bloqueo);
        }
    }
}