package rr;

/**
 * Process - representa um Process Control Block (PCB) simplificado.
 *
 * Cada processo tem:
 *  - PID e nome
 *  - tempo total de CPU necessário (burstTime)
 *  - tempo restante (remainingTime)
 *  - estado actual (ProcessState)
 *  - estatísticas de escalonamento (chegada, espera, conclusão, turnaround)
 *  - um "workload" (Runnable) que é executado a cada tick de CPU.
 *
 * O workload é o que permite demonstrar IPC, sincronização e memória partilhada:
 * dentro dele o processo escreve na RAM partilhada e envia mensagens.
 */
public class Process {

    private final int pid;
    private final String name;
    private final int burstTime;
    private final int arrivalTime;
    private final Runnable workload;

    private int remainingTime;
    private int waitingTime;
    private int turnaroundTime;
    private int completionTime;
    private int firstRunTime = -1;     // para responder ao tempo de resposta
    private ProcessState state;

    public Process(int pid, String name, int burstTime, int arrivalTime, Runnable workload) {
        this.pid = pid;
        this.name = name;
        this.burstTime = burstTime;
        this.remainingTime = burstTime;
        this.arrivalTime = arrivalTime;
        this.workload = workload;
        this.state = ProcessState.NEW;
    }

    /**
     * Executa um quantum de CPU (ou o que resta, se for menor).
     * A cada "tick" simulado:
     *   - corre o workload (que toca em RAM partilhada + envia mensagens)
     *   - decrementa o tempo restante
     *   - dorme 50 ms apenas para o output ser legível
     *
     * Devolve quantos ticks foram realmente executados.
     */
    public int runQuantum(int quantum) {
        int ticksExecutados = 0;
        for (int i = 0; i < quantum && remainingTime > 0; i++) {
            if (workload != null) {
                workload.run();
            }
            remainingTime--;
            ticksExecutados++;
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return ticksExecutados;
    }

    // ---------- getters / setters ----------
    public int getPid()                   { return pid; }
    public String getName()               { return name; }
    public int getBurstTime()             { return burstTime; }
    public int getArrivalTime()           { return arrivalTime; }
    public int getRemainingTime()         { return remainingTime; }
    public int getWaitingTime()           { return waitingTime; }
    public int getTurnaroundTime()        { return turnaroundTime; }
    public int getCompletionTime()        { return completionTime; }
    public int getFirstRunTime()          { return firstRunTime; }
    public ProcessState getState()        { return state; }

    public void setState(ProcessState s)             { this.state = s; }
    public void setCompletionTime(int t)             { this.completionTime = t; }
    public void setTurnaroundTime(int t)             { this.turnaroundTime = t; }
    public void addWaitingTime(int t)                { this.waitingTime += t; }
    public void markFirstRunIfUnset(int currentTime) {
        if (firstRunTime == -1) firstRunTime = currentTime;
    }

    @Override
    public String toString() {
        return String.format("Process{pid=%d, name=%s, burst=%d, rest=%d, estado=%s}",
                pid, name, burstTime, remainingTime, state);
    }
}
