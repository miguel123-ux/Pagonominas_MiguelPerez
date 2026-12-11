package nominas;

/*
 * Guarda las constantes y códigos de error del proyecto.
 * Parámetros: ninguno. Salida: constantes públicas.
 */
public class Constantes {

    // Códigos de salida.
    public static final int CORRECTO = 0;
    public static final int ERROR_GENERACION = 1;
    public static final int ERROR_ES = 2;
    public static final int ERROR_PROCESADOR = -1;

    // Fichero de propiedades y valores por defecto.
    public static final String FICHERO_PROPIEDADES = "transferencias.properties";
    public static final String NOMBRE_POR_DEFECTO = "transfer_data";
    public static final String RUTA_POR_DEFECTO = "./";

    // Tiempos y probabilidades de generación.
    public static final int ESPERA_MINIMA = 1;
    public static final int ESPERA_MAXIMA = 5;
    public static final int ALEATORIO_MINIMO = 1;
    public static final int ALEATORIO_MAXIMO = 100;
    public static final int PORCENTAJE_ERROR = 30;
    public static final int TIEMPO_ENTRE_TRANSFERENCIAS = 10;

    // Rangos de cuentas e importes (en céntimos).
    public static final int TIPO_MINIMO = 1;
    public static final int TIPO_MAXIMO = 2;
    public static final int CUENTA_MINIMA = 10000000;
    public static final int CUENTA_MAXIMA = 99999999;
    public static final int IMPORTE_MINIMO = 150000;
    public static final int IMPORTE_MAXIMO = 300000;
    public static final int SALDO_MINIMO = 150000;
    public static final int SALDO_MAXIMO = 270000;

    // Retardos de validación y espera.
    public static final int RETARDO_INTERNA_MS = 1000;
    public static final int ESPERA_SONDEO_MS = 1000;
}