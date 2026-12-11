package nominas;


import java.io.PrintWriter;
import java.util.List;
/*
 * Tarea Runnable de cada hilo para procesar transferencias y acumular datos.
 * Recibe lista, cuenta, delimitador y escritores; devuelve contadores e importes.
 */
public class ProcesadorTransf implements Runnable {

	private final List<String> transferencias;
    private final String delimitador;
    private final CuentaBancariaEmpresa cuentaBancariaEmpresa;

    private final PrintWriter pwInternas;
    private final PrintWriter pwExternas;
    private final PrintWriter pwSinSaldo;

    private int internas;
    private int externas;
    private int sinSaldo;

    private long centimosProcesados;
    private long centimosPagados;

    // Constructor: guarda las referencias a la lista compartida, la cuenta y los escritores. No devuelve nada.
    public ProcesadorTransf(List<String> transferencias, String delimitador,
            CuentaBancariaEmpresa cuentaBancariaEmpresa, PrintWriter pwInternas,
            PrintWriter pwExternas, PrintWriter pwSinSaldo) {

        this.transferencias = transferencias;
        this.delimitador = delimitador;
        this.cuentaBancariaEmpresa = cuentaBancariaEmpresa;
        this.pwInternas = pwInternas;
        this.pwExternas = pwExternas;
        this.pwSinSaldo = pwSinSaldo;
    }

    // Método run del hilo: va sacando transferencias de una en una hasta vaciar la lista.
    // No recibe parámetros ni devuelve nada.
    @Override
    public void run() {
        while (!Thread.currentThread().isInterrupted()) {
            String transferencia;

            // Sincronizo la lista para que ningún hilo pille la misma transferencia que otro.
            synchronized (transferencias) {
                if (transferencias.isEmpty()) {
                    break;
                }
                transferencia = transferencias.remove(0);
            }

            String cuenta = transferencia.substring(0, 9);
            String textoImporte = transferencia.substring(9 + delimitador.length());
            double importe = Double.parseDouble(textoImporte.replace(',', '.'));
            long centimos = Math.round(importe * 100);
            boolean interna = cuenta.startsWith("1");

            if (interna) {
                try {
                    Thread.sleep(Constantes.RETARDO_INTERNA_MS);
                } catch (InterruptedException e) {
                    // Si interrumpen el hilo, marco otra vez el flag para salir del bucle bien.
                    Thread.currentThread().interrupt();
                }
            }

            centimosProcesados += centimos;
            boolean pagada = cuentaBancariaEmpresa.pagar(importe);

            // Sincronizo cada PrintWriter para que los hilos no pisen líneas al escribir a la vez.
            if (!pagada) {
                synchronized (pwSinSaldo) {
                    pwSinSaldo.println(transferencia);
                }
                sinSaldo++;
            } else {
                centimosPagados += centimos;

                if (interna) {
                    synchronized (pwInternas) {
                        pwInternas.println(transferencia);
                    }
                    internas++;
                } else {
                    synchronized (pwExternas) {
                        pwExternas.println(transferencia);
                    }
                    externas++;
                }
            }
        }
    }

    // Devuelve el total de transferencias que ha procesado este hilo (sin parámetros).
    public int getTotalProcesadas() {
        return internas + externas + sinSaldo;
    }

    // Devuelve cuántas transferencias internas ha pagado este hilo (sin parámetros).
    public int getInternas() {
        return internas;
    }

    // Devuelve cuántas transferencias externas ha pagado este hilo (sin parámetros).
    public int getExternas() {
        return externas;
    }

    // Devuelve cuántas transferencias no se pudieron pagar por falta de saldo (sin parámetros).
    public int getSinSaldo() {
        return sinSaldo;
    }

    // Devuelve en euros el importe total procesado por este hilo (sin parámetros).
    public double getImporteProcesado() {
        return centimosProcesados / 100.0;
    }

    // Devuelve en euros el importe total que sí se ha llegado a pagar en este hilo (sin parámetros).
    public double getImportePagado() {
        return centimosPagados / 100.0;
    }
}