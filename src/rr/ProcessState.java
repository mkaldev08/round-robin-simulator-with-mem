package rr;

/**
 * Estados possíveis de um processo no ciclo de vida do S.O.
 *
 *   NEW        -> processo recém-criado, ainda não admitido pela fila de prontos
 *   READY      -> está na fila de prontos, aguardando o despachante (Dispatcher)
 *   RUNNING    -> está actualmente a usar a CPU
 *   WAITING    -> bloqueado à espera de I/O ou de um recurso (semáforo, msg...)
 *   TERMINATED -> terminou a sua execução
 */
public enum ProcessState {
    NEW,
    READY,
    RUNNING,
    WAITING,
    TERMINATED
}
