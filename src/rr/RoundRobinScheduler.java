package rr;

/**
 * RoundRobinScheduler - implementação do algoritmo Round Robin.
 *
 * Funcionamento:
 *   1) Há uma fila FIFO de processos prontos.
 *   2) O escalonador tira o primeiro da fila e entrega ao Dispatcher.
 *   3) A CPU executa esse processo durante um QUANTUM fixo.
 *   4) Se o processo ainda tem trabalho a fazer, volta para o FIM da fila.
 *      Se terminou, é marcado como TERMINATED e calculam-se as métricas.
 *   5) Repete-se enquanto houver processos na fila.
 *
 * Isto garante que NENHUM processo monopoliza a CPU: cada um tem no máximo
 * "quantum" unidades de tempo de cada vez. É exactamente este o ponto chave
 * do Round Robin (escolhido pelo grupo).
 */
public class RoundRobinScheduler {

    private final ReadyQueue readyQueue;
    private final CPU cpu;
    private final Dispatcher dispatcher;
    private final int quantum;

    private int currentTime = 0;

    public RoundRobinScheduler(ReadyQueue readyQueue, CPU cpu,
                               Dispatcher dispatcher, int quantum) {
        if (quantum <= 0) {
            throw new IllegalArgumentException("Quantum tem de ser positivo");
        }
        this.readyQueue = readyQueue;
        this.cpu = cpu;
        this.dispatcher = dispatcher;
        this.quantum = quantum;
    }

    public void addProcess(Process p) {
        readyQueue.enqueue(p);
        System.out.printf("[SCHED] %s admitido na fila de prontos | Fila=%s%n",
                p.getName(), readyQueue.snapshot());
    }

    public void run() {
        System.out.println();
        System.out.println("====================================================");
        System.out.printf ("  INICIO DO ESCALONAMENTO ROUND ROBIN (quantum = %d)%n", quantum);
        System.out.println("====================================================");

        while (!readyQueue.isEmpty()) {
            Process p = readyQueue.dequeue();

            // Quanto tempo o processo esperou desde a última vez que correu / chegou?
            // (Simplificação: assumimos chegada em t=0 para todos.)
            p.markFirstRunIfUnset(currentTime);

            System.out.printf("%n[t=%d] >>> Selecionado %s | Fila restante=%s%n",
                    currentTime, p.getName(), readyQueue.snapshot());

            dispatcher.dispatch(p, cpu, readyQueue);
            int executados = cpu.run(quantum);
            currentTime += executados;

            // Como o Dispatcher já recoloca o processo antigo na fila quando
            // entra um novo, aqui só tratamos o caso final: se o processo
            // acabou agora, marcamos como terminado. Se ainda tem trabalho e
            // foi o último a executar, devolvemo-lo à fila.
            if (p.getRemainingTime() == 0) {
                p.setState(ProcessState.TERMINATED);
                p.setCompletionTime(currentTime);
                p.setTurnaroundTime(currentTime - p.getArrivalTime());
                int espera = p.getTurnaroundTime() - p.getBurstTime();
                p.addWaitingTime(espera);
                cpu.unload();
                System.out.printf("[t=%d] *** %s TERMINOU (turnaround=%d, espera=%d)%n",
                        currentTime, p.getName(), p.getTurnaroundTime(), espera);
            } else if (cpu.getCurrent() == p) {
                cpu.unload();
                readyQueue.enqueue(p);
            }
        }

        System.out.println();
        System.out.println("====================================================");
        System.out.printf ("  FIM DO ESCALONAMENTO | tempo total = %d unidades%n", currentTime);
        System.out.println("====================================================");
    }

    public int getCurrentTime() {
        return currentTime;
    }

    public int getQuantum() {
        return quantum;
    }
}
