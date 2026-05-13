package rr;

import java.util.LinkedList;
import java.util.Queue;
import java.util.StringJoiner;
import java.util.concurrent.locks.ReentrantLock;

/**
 * ReadyQueue - fila FIFO de processos prontos para usar a CPU.
 *
 * No Round Robin, a fila funciona como round-robin clássico:
 *   - novos processos vão para o fim da fila
 *   - o despachante retira sempre da cabeça
 *   - processos que esgotam o quantum mas ainda têm trabalho regressam ao fim
 *
 * Usamos um ReentrantLock para garantir acesso seguro caso vários threads
 * (consumidor de mensagens, escalonador, etc.) toquem na fila em simultâneo.
 */
public class ReadyQueue {

    private final Queue<Process> queue = new LinkedList<>();
    private final ReentrantLock lock = new ReentrantLock();

    public void enqueue(Process p) {
        lock.lock();
        try {
            p.setState(ProcessState.READY);
            queue.add(p);
        } finally {
            lock.unlock();
        }
    }

    public Process dequeue() {
        lock.lock();
        try {
            return queue.poll();
        } finally {
            lock.unlock();
        }
    }

    public boolean isEmpty() {
        lock.lock();
        try {
            return queue.isEmpty();
        } finally {
            lock.unlock();
        }
    }

    public int size() {
        lock.lock();
        try {
            return queue.size();
        } finally {
            lock.unlock();
        }
    }

    /** Mostra o estado actual da fila (útil para depuração / output didáctico). */
    public String snapshot() {
        lock.lock();
        try {
            StringJoiner sj = new StringJoiner(", ", "[", "]");
            for (Process p : queue) {
                sj.add(p.getName() + "(r=" + p.getRemainingTime() + ")");
            }
            return sj.toString();
        } finally {
            lock.unlock();
        }
    }
}
