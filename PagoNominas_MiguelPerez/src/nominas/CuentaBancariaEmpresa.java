package nominas;

/*
 * Cuenta de la empresa con saldo en céntimos y acceso seguro entre hilos.
 * Recibe el saldo inicial en céntimos y devuelve si se pudo pagar o los saldos.
 */
public class CuentaBancariaEmpresa {
	private long saldoCentimos;

    // Constructor: recibe el saldo inicial en euros, lo pasa a céntimos y no devuelve nada.
    public CuentaBancariaEmpresa(double saldo) {
        // Paso todo a céntimos para no tener fallos de decimales con double.
        this.saldoCentimos = Math.round(saldo * 100);
    }

    // Intenta pagar una nómina: recibe el importe en euros y devuelve true si hay saldo o false si no llega.
    public synchronized boolean pagar(double importe) {
        long importeCentimos = Math.round(importe * 100);

        if (saldoCentimos >= importeCentimos) {
            saldoCentimos -= importeCentimos;
            return true;
        }

        return false;
    }
}