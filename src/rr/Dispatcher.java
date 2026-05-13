package rr;

/**
 * Dispatcher - responsável pela TROCA DE CONTEXTO.
 *
 * É o componente que efectivamente provoca a "alternância da CPU" (item 3
 * do enunciado). Quando o escalonador decide qual o próximo processo,
 * é o Dispatcher que:
 *   1) retira o processo actual da CPU (se houver),
 *   2) põe-no de volta na fila de prontos (se ainda não terminou),
 *   3) carrega o novo processo na CPU.
 *
 * Aqui também guardamos o contador de trocas de contexto, métrica clássica
 * de desempenho do Round Robin.
 */
public class Dispatcher {

    private int contextSwitches = 0;
    private boolean firstDispatch = true;

    public void dispatch(Process proximo, CPU cpu, ReadyQueue readyQueue) {
        Process antigo = cpu.getCurrent();

        if (antigo != null) {
            cpu.unload();
            if (antigo.getRemainingTime() > 0) {
                System.out.printf("  [DISP] Troca de contexto: %s -> %s "
                                + "(antigo volta para a fila)%n",
                        antigo.getName(), proximo.getName());
                readyQueue.enqueue(antigo);
            } else {
                System.out.printf("  [DISP] %s terminou. A carregar %s%n",
                        antigo.getName(), proximo.getName());
            }
        } else if (firstDispatch) {
            System.out.printf("  [DISP] A carregar o 1.º processo na CPU: %s%n",
                    proximo.getName());
        } else {
            System.out.printf("  [DISP] Troca de contexto -> %s%n", proximo.getName());
        }

        if (!firstDispatch) {
            contextSwitches++;
        }
        firstDispatch = false;
        cpu.load(proximo);
    }

    public int getContextSwitches() {
        return contextSwitches;
    }
}
