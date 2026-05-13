package rr;

/**
 * CPU - representa o processador. Aqui só temos uma (mono-núcleo simulado).
 *
 * Sabe apenas:
 *   - qual o processo carregado (current)
 *   - executar esse processo por um determinado quantum
 *
 * Não decide nada sobre escalonamento: isso é responsabilidade do
 * RoundRobinScheduler e do Dispatcher.
 */
public class CPU {

    private Process current;
    private int totalTicksExecutados = 0;

    /** Carrega um processo na CPU (passa-o a RUNNING). */
    public void load(Process p) {
        this.current = p;
        p.setState(ProcessState.RUNNING);
    }

    /** Retira o processo actual da CPU (não decide o que fazer com ele a seguir). */
    public Process unload() {
        Process p = this.current;
        this.current = null;
        return p;
    }

    public Process getCurrent() {
        return current;
    }

    /**
     * Executa o processo actual durante "quantum" ticks (ou até terminar).
     * Devolve quantos ticks foram realmente consumidos.
     */
    public int run(int quantum) {
        if (current == null) return 0;
        System.out.printf("  [CPU ] >>> A executar %s | quantum=%d | restante=%d%n",
                current.getName(), quantum, current.getRemainingTime());
        int ticks = current.runQuantum(quantum);
        totalTicksExecutados += ticks;
        System.out.printf("  [CPU ] <<< Fim do quantum de %s | executou=%d | restante=%d%n",
                current.getName(), ticks, current.getRemainingTime());
        return ticks;
    }

    public int getTotalTicksExecutados() {
        return totalTicksExecutados;
    }
}
