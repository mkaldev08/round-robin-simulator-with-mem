# Escalonamento Round Robin — Laboratório de Sistemas Operativos

Implementação em **Java** do algoritmo de escalonamento **Round Robin**,
demonstrando os 5 requisitos do enunciado:

| # | Requisito                              | Onde está implementado                              |
|---|----------------------------------------|-----------------------------------------------------|
| 1 | Comunicação entre processos            | `Main.MessageBus.enviar / receber`                  |
| 2 | Sincronização entre processos          | `Main.SharedMemory` (`Semaphore` como mutex)        |
| 3 | Alternância da CPU                     | `RoundRobinScheduler` + `Dispatcher`                |
| 4 | Filas de mensagens com Threads         | `BlockingQueue` + `Thread-Consumidor-Mensagens`     |
| 5 | Compartilhamento da memória RAM        | `Main.SharedMemory` (`AtomicInteger` + log)         |

A escolha de Java é deliberada: **o mesmo código corre em Mandriva Linux e em
Windows sem alterações**, o que satisfaz o requisito de instalar os dois S.O.
em VirtualBox e correr o trabalho em ambos.

---

## Estrutura

```
src/
├── Main.java                  # ponto de entrada + RAM partilhada + fila de mensagens
├── Process.java               # PCB simplificado de um processo
├── ProcessState.java          # enum dos estados (NEW, READY, RUNNING, ...)
├── ReadyQueue.java            # fila FIFO thread-safe de prontos
├── RoundRobinScheduler.java   # algoritmo Round Robin
├── CPU.java                   # processador (executa o processo activo)
└── Dispatcher.java            # troca de contexto
```

---

## Pré-requisitos

Tanto no Mandriva como no Windows é só preciso ter o **JDK 11 ou superior**.

Verificar:
```
java -version
javac -version
```

### Instalar JDK no Mandriva
```
sudo urpmi java-openjdk-devel
```
ou, em versões recentes do Mandriva/Mageia:
```
sudo dnf install java-17-openjdk-devel
```

### Instalar JDK no Windows
Descarregar o **OpenJDK** (Adoptium / Temurin) em
<https://adoptium.net> e instalar. No final adicionar a pasta `bin` do JDK ao
`PATH` (o instalador costuma fazer isso por defeito).

---

## Compilar

A partir da pasta-pai de `src/`:

### Mandriva (terminal)
```
cd src
javac *.java
```

### Windows (cmd ou PowerShell)
```
cd src
javac *.java
```

(Os comandos são iguais — Java é multi-plataforma.)

---

## Executar

```
java Main
```

Vais ver, em tempo real:

* a admissão de cada processo na fila de prontos,
* o **Dispatcher** a fazer trocas de contexto a cada `quantum` (= 2),
* cada processo a **escrever na RAM partilhada** (protegido por semáforo),
* cada processo a **enviar mensagens** para outros,
* a **thread consumidora** a drenar a fila de mensagens em paralelo,
* no final, um relatório com tempos de turnaround, espera e número de
  trocas de contexto.

---

## Como alterar o algoritmo / parâmetros

* **Quantum**: alterar a variável `quantum` em `Main.main(...)`.
* **Mais processos**: criar mais instâncias de `Process` e fazer
  `scheduler.addProcess(...)`.
* **Outro burst time / outra carga de trabalho**: o construtor de `Process`
  recebe `(pid, nome, burstTime, arrivalTime, Runnable workload)` — o
  `workload` é a função executada a cada tick de CPU.

---

## Notas para a defesa do trabalho

* O **Dispatcher** é o componente que materializa o conceito de *alternância
  da CPU*: sempre que o quantum termina, é ele quem retira o processo
  corrente e carrega o seguinte, contando as trocas de contexto.
* A **`SharedMemory`** usa `Semaphore(1, true)` (binário e justo) para
  garantir exclusão mútua. Como o consumidor de mensagens corre num thread
  separado e também escreve na RAM, há **contenção real** sobre o semáforo
  — não é apenas decorativo.
* A **`BlockingQueue`** é a estrutura clássica de fila de mensagens entre
  threads em Java; é o equivalente directo a uma *message queue* do S.O.
* Como o grupo é obrigado a usar um algoritmo diferente dos outros grupos,
  basta substituir `RoundRobinScheduler` por outro (FCFS, SJF, Prioridade,
  etc.) — a arquitectura está preparada para isso porque `CPU`, `Dispatcher`
  e `ReadyQueue` são reutilizáveis.
