package rr;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Main - demonstra os 5 requisitos do enunciado em conjunto com o
 * escalonador Round Robin:
 *
 *   1.º Comunicação entre processos    -> via MessageBus (envio/recepção)
 *   2.º Sincronização entre processos  -> Semáforo (mutex) sobre a RAM
 *   3.º Alternância da CPU             -> Round Robin + Dispatcher
 *   4.º Filas de mensagens com Threads -> BlockingQueue + Thread Consumidor
 *   5.º Compartilhamento da memória RAM -> classe SharedMemory (AtomicInteger
 *                                          + lista de logs protegida por mutex)
 *
 * Cada processo, ao ser despachado pela CPU, executa o seu "workload"
 * (definido em Process). É dentro desse workload que ele escreve na RAM
 * partilhada e envia mensagens — tudo enquanto a CPU vai alternando entre
 * processos por causa do Round Robin.
 */
public class Main {

    // ===================================================================
    //  Item 5: MEMÓRIA RAM PARTILHADA
    //  Item 2: SINCRONIZAÇÃO (mutex via Semaphore)
    // ===================================================================
    static class SharedMemory {
        private final AtomicInteger contadorGlobal = new AtomicInteger(0);
        private final List<String> log = new ArrayList<>();
        private final Semaphore mutex = new Semaphore(1, true); // semáforo binário (justo)

        public void escrever(String quem, String dado) {
            try {
                mutex.acquire();                       // <-- secção crítica
                int valor = contadorGlobal.incrementAndGet();
                String linha = "RAM[" + valor + "] gravado por " + quem + ": " + dado;
                log.add(linha);
                System.out.printf("       [RAM ] %s%n", linha);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                mutex.release();                       // <-- liberta a secção crítica
            }
        }

        public int valorActual()   { return contadorGlobal.get(); }
        public int totalEscritas() { return log.size(); }
    }

    // ===================================================================
    //  Item 1: COMUNICAÇÃO ENTRE PROCESSOS (IPC)
    //  Item 4: FILA DE MENSAGENS + THREADS
    // ===================================================================
    static class MessageBus {
        private final BlockingQueue<String> fila = new LinkedBlockingQueue<>();
        private final AtomicInteger entregues = new AtomicInteger(0);

        public void enviar(String de, String para, String msg) {
            String pacote = String.format("%s -> %s : %s", de, para, msg);
            fila.offer(pacote);
            System.out.printf("       [MSG ] ENVIADA %s (fila tem %d)%n", pacote, fila.size());
        }

        public String receber(long timeoutMs) throws InterruptedException {
            return fila.poll(timeoutMs, TimeUnit.MILLISECONDS);
        }

        public int tamanho()   { return fila.size(); }
        public int entregues() { return entregues.get(); }
        public void marcarEntregue() { entregues.incrementAndGet(); }
    }

    // ===================================================================
    //  MAIN
    // ===================================================================
    public static void main(String[] args) throws InterruptedException {

        System.out.println("############################################################");
        System.out.println("#   SIMULADOR DE ESCALONAMENTO ROUND ROBIN                 #");
        System.out.println("#   Sistema Operativo: corre em Mandriva Linux e Windows   #");
        System.out.println("#   Linguagem: Java (multi-plataforma)                     #");
        System.out.println("############################################################");

        // ---- recursos partilhados ----
        SharedMemory ram = new SharedMemory();
        MessageBus   bus = new MessageBus();

        // ---- Thread consumidor de mensagens (item 4) ----
        // Corre em paralelo com o escalonador e drena a fila de mensagens,
        // demonstrando IPC real entre threads e gerando contenção genuína
        // sobre o semáforo da RAM.
        Thread consumidor = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    String msg = bus.receber(100);
                    if (msg != null) {
                        bus.marcarEntregue();
                        System.out.printf("       [THR ] Consumidor recebeu: %s%n", msg);
                        // o consumidor também escreve na RAM -> contenção real no semáforo
                        ram.escrever("Consumidor", "ack(" + msg + ")");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }, "Thread-Consumidor-Mensagens");
        consumidor.setDaemon(true);
        consumidor.start();

        // ---- Processos com workloads diferentes ----
        // Cada Runnable corre a cada tick de CPU desse processo.
        Process p1 = new Process(1, "P1-Produtor", 6, 0, () -> {
            ram.escrever("P1", "incrementa contador");
            bus.enviar("P1", "P2", "ping");
        });

        Process p2 = new Process(2, "P2-Worker", 4, 0, () -> {
            ram.escrever("P2", "processa dados");
            bus.enviar("P2", "P3", "tarefa-pronta");
        });

        Process p3 = new Process(3, "P3-Pesado", 8, 0, () -> {
            ram.escrever("P3", "calculo demorado");
            bus.enviar("P3", "P1", "resultado-parcial");
        });

        Process p4 = new Process(4, "P4-Logger", 3, 0, () -> {
            ram.escrever("P4", "regista evento");
        });

        // ---- Configuração do escalonador ----
        int quantum = 2;                          // 2 unidades de tempo por processo
        ReadyQueue fila      = new ReadyQueue();
        CPU                  cpu       = new CPU();
        Dispatcher           dispatch  = new Dispatcher();
        RoundRobinScheduler scheduler = new RoundRobinScheduler(fila, cpu, dispatch, quantum);

        scheduler.addProcess(p1);
        scheduler.addProcess(p2);
        scheduler.addProcess(p3);
        scheduler.addProcess(p4);

        // ---- Execução ----
        long t0 = System.currentTimeMillis();
        scheduler.run();
        long t1 = System.currentTimeMillis();

        // Deixar o consumidor drenar o que sobrou
        Thread.sleep(300);
        consumidor.interrupt();
        consumidor.join(500);

        // ---- Relatório final ----
        List<Process> todos = List.of(p1, p2, p3, p4);
        imprimirRelatorio(todos, scheduler, dispatch, ram, bus, (t1 - t0));
    }

    private static void imprimirRelatorio(List<Process> processos,
                                          RoundRobinScheduler sched,
                                          Dispatcher dispatch,
                                          SharedMemory ram,
                                          MessageBus bus,
                                          long tempoRealMs) {
        System.out.println();
        System.out.println("============================================================");
        System.out.println("                     RELATORIO FINAL");
        System.out.println("============================================================");
        System.out.printf("Quantum utilizado..............: %d%n", sched.getQuantum());
        System.out.printf("Tempo total de simulacao (CPU).: %d unidades%n", sched.getCurrentTime());
        System.out.printf("Tempo real decorrido...........: %d ms%n", tempoRealMs);
        System.out.printf("Trocas de contexto.............: %d%n", dispatch.getContextSwitches());
        System.out.printf("Escritas na RAM partilhada.....: %d%n", ram.totalEscritas());
        System.out.printf("Mensagens entregues............: %d%n", bus.entregues());
        System.out.printf("Mensagens ainda na fila........: %d%n", bus.tamanho());

        System.out.println();
        System.out.println("--- Estatisticas por processo ---");
        System.out.printf("%-14s %8s %10s %12s %10s %8s%n",
                "Processo", "Burst", "Chegada", "Conclusao", "Turnaround", "Espera");
        double somaTurn = 0, somaEsp = 0;
        for (Process p : processos) {
            System.out.printf("%-14s %8d %10d %12d %10d %8d%n",
                    p.getName(),
                    p.getBurstTime(),
                    p.getArrivalTime(),
                    p.getCompletionTime(),
                    p.getTurnaroundTime(),
                    p.getWaitingTime());
            somaTurn += p.getTurnaroundTime();
            somaEsp  += p.getWaitingTime();
        }
        int n = processos.size();
        System.out.printf("%nMedia de turnaround : %.2f%n", somaTurn / n);
        System.out.printf("Media de espera     : %.2f%n", somaEsp  / n);

        System.out.println();
        System.out.println("--- Itens do enunciado demonstrados ---");
        System.out.println(" 1) Comunicacao entre processos     -> MessageBus.enviar/receber");
        System.out.println(" 2) Sincronizacao entre processos   -> Semaphore (mutex) em SharedMemory");
        System.out.println(" 3) Alternancia da CPU              -> RoundRobinScheduler + Dispatcher");
        System.out.println(" 4) Filas de mensagens com Threads  -> BlockingQueue + Thread-Consumidor");
        System.out.println(" 5) Memoria RAM partilhada          -> classe SharedMemory (AtomicInteger + log)");
        System.out.println("============================================================");
    }
}
