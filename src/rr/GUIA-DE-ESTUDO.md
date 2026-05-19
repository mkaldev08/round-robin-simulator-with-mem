# Guia Completo — Escalonamento Round Robin e Sistemas Operativos

> Documento de estudo para dominar o trabalho prático de laboratório.
> Cobre todos os conceitos teóricos, as suas relações, palavras-chave em
> inglês e o que precisas de saber explicar na defesa oral.

---

## Índice

1. [Visão geral: o que é um S.O. e porquê escalonar](#1-visão-geral)
2. [Processo, Thread e PCB](#2-processo-thread-e-pcb)
3. [Estados de um processo e diagrama de transições](#3-estados-de-um-processo)
4. [Escalonamento — taxonomia geral](#4-escalonamento-geral)
5. [Métricas de desempenho](#5-métricas-de-desempenho)
6. [Algoritmos clássicos de escalonamento](#6-algoritmos-clássicos)
7. [Round Robin em profundidade](#7-round-robin-em-profundidade)
8. [Dispatcher e Context Switch](#8-dispatcher-e-context-switch)
9. [Item 1 — Inter-Process Communication (IPC)](#9-item-1--ipc)
10. [Item 2 — Sincronização e Secção Crítica](#10-item-2--sincronização)
11. [Item 3 — Alternância da CPU (mapeamento no código)](#11-item-3--alternância-da-cpu)
12. [Item 4 — Filas de mensagens com Threads](#12-item-4--filas-de-mensagens)
13. [Item 5 — Memória RAM partilhada](#13-item-5--memória-partilhada)
14. [Análise do código entregue, classe a classe](#14-análise-do-código)
15. [VirtualBox, Mandriva e Windows — o lado prático](#15-virtualbox-mandriva-e-windows)
16. [Glossário inglês ↔ português](#16-glossário)
17. [Perguntas típicas de defesa oral](#17-perguntas-de-defesa)
18. [Plano de estudo recomendado](#18-plano-de-estudo)

---

## 1. Visão geral

Um **Sistema Operativo** (Operating System, **OS**) é o software que faz a
ponte entre o *hardware* e as aplicações do utilizador. Tem quatro
responsabilidades centrais:

| Responsabilidade        | Termo em inglês        | O que faz                                          |
|-------------------------|------------------------|----------------------------------------------------|
| Gestão de processos     | Process management     | Cria, escalona, termina processos                  |
| Gestão de memória       | Memory management      | Aloca/liberta RAM, gere memória virtual            |
| Gestão de ficheiros     | File system management | Organiza dados em ficheiros e directórios          |
| Gestão de I/O           | I/O management         | Drivers, periféricos, comunicação com o hardware   |

O **escalonamento** (*scheduling*) nasce de uma realidade simples: existem
**mais processos do que CPUs**. Como só um processo pode estar a usar uma
CPU em cada instante, o S.O. tem de decidir *quem corre, quando, e durante
quanto tempo*. Esse árbitro chama-se **scheduler** (escalonador).

A ilusão de que tudo corre "ao mesmo tempo" num PC com uma única CPU é
chamada **multiprogramação** (*multiprogramming*) ou, quando há comutação
rápida entre processos, **time-sharing** (partilha de tempo).

---

## 2. Processo, Thread e PCB

### Programa vs Processo

Um **programa** é um ficheiro estático no disco (bytes). Um **processo**
(*process*) é uma instância **em execução** desse programa: tem código
carregado em memória, valores nos registos, uma pilha (*stack*), um
*heap*, ficheiros abertos, etc.

> *Programa está para receita assim como processo está para o bolo a ser feito.*

### Thread

Uma **thread** (linha de execução) é uma unidade mais leve de execução
**dentro** de um processo. Várias threads do mesmo processo **partilham**
o mesmo espaço de endereçamento (heap, dados globais) mas têm pilhas e
registos separados.

Comparativo essencial:

| Característica          | Processo           | Thread                  |
|-------------------------|--------------------|-------------------------|
| Espaço de endereçamento | Próprio (isolado)  | Partilhado com irmãs    |
| Criação                 | Cara (*expensive*) | Barata (*lightweight*)  |
| Comunicação             | Via IPC explícito  | Via memória partilhada  |
| Falha de uma            | Não afecta outras  | Pode derrubar o processo|

Modelos de mapeamento thread→kernel:
- **1:1** (Linux, Windows modernos) — cada thread do utilizador é uma thread do kernel.
- **M:1** (*green threads* antigos) — várias threads do utilizador, uma só do kernel.
- **M:N** — várias do utilizador para várias do kernel (mais complexo).

### PCB — Process Control Block

O **PCB** é a estrutura de dados onde o kernel guarda **tudo** sobre um
processo. Quando o S.O. faz uma troca de contexto, salva e restaura o
PCB. Conteúdo típico:

- **PID** (*Process ID*) — identificador único.
- **Estado** actual (READY, RUNNING, etc.).
- **Program Counter** (PC) — qual a próxima instrução.
- **Registos da CPU** (*CPU registers*).
- **Informação de escalonamento** — prioridade, ponteiros para a fila.
- **Informação de memória** — tabela de páginas, limites do segmento.
- **Informação de I/O** — ficheiros abertos, periféricos em uso.
- **Estatísticas** — tempo de CPU usado, tempo de criação, etc.

No teu código, a classe `Process.java` é uma **versão simplificada de
um PCB**.

---

## 3. Estados de um processo

Os 5 estados clássicos (que tens no teu `ProcessState.java`):

```
        admit              dispatch
NEW ───────────► READY ───────────────► RUNNING ────► TERMINATED
                  ▲                     │  │
                  │  timeout/preempção  │  │  I/O ou
                  └─────────────────────┘  │  wait
                  │                        ▼
                  └────── I/O done ──── WAITING
```

Em inglês: **NEW** (criado), **READY** (pronto), **RUNNING** (em execução),
**WAITING** ou **BLOCKED** (bloqueado), **TERMINATED** ou **ZOMBIE**
(terminou mas o PCB ainda existe até o pai ler o código de saída).

Transições importantes e o seu nome em inglês:

- **Admit** — long-term scheduler admite o processo na fila de prontos.
- **Dispatch** — short-term scheduler escolhe-o para correr; dispatcher faz o context switch.
- **Preempt** / **timeout** — quantum acabou, volta a READY.
- **I/O request** — pede operação lenta, vai para WAITING.
- **I/O complete** — voltou de WAITING para READY.
- **Exit** — terminou, vai para TERMINATED.

---

## 4. Escalonamento geral

### Três níveis de scheduler

| Nível        | Nome em inglês          | Frequência   | Decide                          |
|--------------|-------------------------|--------------|---------------------------------|
| Longo prazo  | Long-term / job scheduler | Segundos/min | Que processos admite no sistema |
| Médio prazo  | Mid-term scheduler      | Esporádico   | Swap-out / swap-in para o disco |
| Curto prazo  | Short-term / CPU scheduler | Milissegundos | Qual processo READY vai correr |

O **Round Robin** é um *short-term scheduler*. É ele que está implementado
no teu projecto (`RoundRobinScheduler.java`).

### Preemptivo vs Não-preemptivo

- **Não-preemptivo** (*non-preemptive* / *cooperative*) — o processo só
  larga a CPU voluntariamente (termina ou pede I/O). Exemplos: FCFS, SJF puro.
- **Preemptivo** (*preemptive*) — o S.O. **pode tirar** a CPU ao processo
  (porque o quantum acabou, porque chegou outro de maior prioridade, etc.).
  Exemplos: Round Robin, SRTF, Priority preemptive.

Round Robin é **preemptivo por timer**: um interrupt do *timer hardware*
dispara quando o quantum expira e força a saída do processo.

---

## 5. Métricas de desempenho

São o vocabulário de avaliação dos algoritmos. Sabê-las de cor é meio
caminho andado para a defesa oral.

| Métrica em inglês     | Tradução        | Definição                                                      |
|-----------------------|-----------------|----------------------------------------------------------------|
| **CPU utilization**   | Utilização CPU  | % do tempo em que a CPU está ocupada                           |
| **Throughput**        | Vazão           | Nº de processos terminados por unidade de tempo                |
| **Turnaround time**   | Tempo de vida   | Conclusão − Chegada (`completion − arrival`)                   |
| **Waiting time**      | Tempo de espera | Tempo total que o processo passou em READY (não em RUNNING)    |
| **Response time**     | Tempo de resposta | Primeira execução − Chegada (importante em sistemas interactivos) |
| **Fairness**          | Equidade        | Todos os processos progridem? Há *starvation*?                 |

Relações úteis:
- `Turnaround = Waiting + Burst time + I/O time`
- Para minimizar o **turnaround médio**, SJF é óptimo.
- Para minimizar **response time**, Round Robin é excelente.
- Em sistemas batch quer-se **alto throughput**, em sistemas interactivos
  quer-se **baixo response time**.

---

## 6. Algoritmos clássicos

Conhecer estes é obrigatório porque a defesa pode incidir sobre "porque
escolheram Round Robin e não X".

### FCFS — First-Come, First-Served

O primeiro a chegar é o primeiro a ser servido. Simples (uma fila FIFO),
não-preemptivo. Sofre do **convoy effect**: um processo longo segura
todos os outros atrás.

### SJF — Shortest Job First (e SRTF)

Escolhe o processo com **menor burst** próximo. Óptimo para tempo de
espera médio. Problema: como saber o burst antes de executar? Estima-se.
**SRTF** (*Shortest Remaining Time First*) é a versão preemptiva.
Pode causar **starvation** (processos longos nunca correm).

### Priority Scheduling

Cada processo tem prioridade. Maior prioridade corre primeiro. Pode ser
preemptivo ou não. **Starvation** é o problema clássico. Solução:
**aging** (envelhecer prioridade — aumentá-la com o tempo de espera).

### Round Robin (RR)

(Detalhado na próxima secção — é o vosso algoritmo.)

### Multilevel Queue / Multilevel Feedback Queue

Várias filas com algoritmos diferentes (ex.: foreground com RR,
background com FCFS). Na versão *feedback*, processos podem **mudar de
fila** consoante comportamento (CPU-bound vs I/O-bound). É o modelo
usado por **Linux** (CFS — *Completely Fair Scheduler*) e por **Windows**.

---

## 7. Round Robin em profundidade

### Como funciona

1. Existe uma **fila FIFO** de processos prontos (*ready queue*).
2. O *scheduler* tira o processo da cabeça.
3. A CPU executa-o durante um **time quantum** (também chamado *time slice*).
4. Quando o quantum termina:
   - se o processo **acabou**, é marcado TERMINATED;
   - se ainda tem trabalho, vai para o **fim da fila**, em READY.
5. Repete-se.

Resultado: todos os processos recebem CPU de forma circular ("round
robin" = rotação cíclica), nenhum monopoliza.

### O quantum — a decisão crítica

| Quantum     | Consequência                                                                  |
|-------------|--------------------------------------------------------------------------------|
| Muito pequeno (1 ms) | Muitas trocas de contexto → overhead alto, mas baixa response time   |
| Muito grande (~∞)    | Degenera em FCFS, response time péssimo, mas pouco overhead           |
| Regra prática        | ~80% dos *bursts* devem caber num quantum; típico 10–100 ms em Linux  |

No teu código, `quantum = 2` significa que cada processo executa no
máximo 2 *ticks* por vez antes de ser preemptado.

### Exemplo manual (para defesa)

Quatro processos chegam todos em `t = 0` com os bursts:
- P1 = 6, P2 = 4, P3 = 8, P4 = 3, quantum = 2.

Diagrama de Gantt:

```
| P1 | P2 | P3 | P4 | P1 | P2 | P3 | P4 | P1 | P2 | P3 | P3 |
0    2    4    6    8    10   12   14   15  17   19   21   ...
```

> Exercício: calcula manualmente o turnaround e waiting de cada processo
> e compara com o output do programa. Saber fazer isto à mão impressiona
> qualquer júri.

### Vantagens e desvantagens

**Vantagens** ✓
- Justo (cada processo recebe a sua fatia).
- Boa *response time* — ideal para sistemas interactivos e *time-sharing*.
- Simples de implementar (uma fila + um *timer*).
- Sem *starvation* (todos correm, mais cedo ou mais tarde).

**Desvantagens** ✗
- Trocas de contexto frequentes (custam ciclos de CPU).
- *Turnaround* médio pior do que SJF.
- Performance muito sensível ao valor do quantum.
- Não diferencia processos importantes de processos triviais.

### Onde se usa na vida real

Praticamente todos os S.O. interactivos usam **Round Robin como
componente**, geralmente dentro de uma estrutura multinível. Linux,
Windows, macOS, Android, iOS — todos têm RR como ingrediente.

---

## 8. Dispatcher e Context Switch

O **dispatcher** é o módulo que executa fisicamente a troca de contexto
(*context switch*). É invocado pelo scheduler com a decisão "agora
corre o processo X".

### O que acontece num context switch

1. Interrupt do *timer* (ou syscall ou outro evento).
2. CPU passa a *kernel mode* (modo privilegiado).
3. O *kernel* **salva o estado** do processo actual no PCB:
   - Program Counter, registos, *stack pointer*, flags.
4. O *kernel* escolhe o próximo processo (chama o scheduler).
5. O *kernel* **restaura o estado** desse processo a partir do PCB.
6. CPU regressa a *user mode*, agora executando o novo processo.

Tudo isto demora normalmente entre **1 e 10 microssegundos** em hardware
moderno — chama-se **dispatch latency**. É **overhead puro**: tempo em
que a CPU não está a fazer trabalho útil. Por isso quanto mais frequente
o context switch, pior.

### No teu código

A classe `Dispatcher.java` simula esta operação: faz `cpu.unload()` do
antigo, recoloca-o na fila (se ainda tem trabalho), faz `cpu.load()` do
novo, e incrementa o contador `contextSwitches`. A correcção que fizeste
de **não contar o 1.º despacho** como troca de contexto está
tecnicamente certa: a primeira atribuição da CPU não é uma "troca".

---

## 9. Item 1 — IPC

**IPC** = *Inter-Process Communication*, comunicação entre processos.
Porque é necessária? Porque processos estão **isolados** uns dos outros
(têm espaços de endereçamento separados, é uma protecção do S.O.), e
mesmo assim por vezes precisam de trocar dados (ex.: o navegador comunica
com o servidor de fontes do sistema).

### Os 6 mecanismos clássicos

| Mecanismo          | Inglês          | Característica                                              |
|--------------------|-----------------|-------------------------------------------------------------|
| Memória partilhada | Shared memory   | Rápida; precisa de sincronização explícita                  |
| Passagem de mensagens | Message passing | Mais lenta; mais segura; sem estado partilhado            |
| Tubos              | Pipes           | Comunicação unidireccional entre pai e filho                |
| Tubos com nome     | Named pipes / FIFOs | Como pipes, mas via ficheiro no sistema de ficheiros    |
| Sockets            | Sockets         | Funciona até em rede (TCP/UDP)                              |
| Sinais             | Signals         | Eventos assíncronos (SIGINT, SIGTERM, etc.)                 |

### Dois paradigmas fundamentais

- **Shared memory** — produtor e consumidor lêem/escrevem o mesmo bloco.
  Rápido (não passa pelo kernel a cada operação), mas exige **sincronização**.
- **Message passing** — `send(destino, msg)` e `receive(origem, msg)`.
  Pode ser **síncrono** (bloqueia até a outra parte responder, *rendezvous*)
  ou **assíncrono** (deposita na fila e segue).

> **Regra de ouro:** *"Don't communicate by sharing memory; share memory
> by communicating"* — Rob Pike. Tradução prática: prefere mensagens, é
> mais difícil enganares-te.

No teu projecto, a classe `MessageBus` implementa **message passing
assíncrono via fila** (item 1 + item 4 em simultâneo).

---

## 10. Item 2 — Sincronização

### O problema da secção crítica

Imagina dois processos a fazer `contador++`. Por baixo, isso são 3
instruções: *load*, *increment*, *store*. Se o S.O. preempta o primeiro
entre o *load* e o *store*, podes perder um incremento. Isto chama-se
**race condition** — o resultado depende da ordem (azarada) de
execução.

A zona de código que toca em recursos partilhados chama-se **critical
section** (secção crítica). Para tornar o programa correcto, queremos
três propriedades:

1. **Mutual exclusion** — só um na secção crítica de cada vez.
2. **Progress** — se ninguém está dentro, alguém pode entrar.
3. **Bounded waiting** — ninguém espera para sempre (sem *starvation*).

### Ferramentas de sincronização

| Ferramenta       | Inglês          | Como funciona                                                     |
|------------------|-----------------|-------------------------------------------------------------------|
| **Mutex**        | Mutex (lock)    | Binário: livre/ocupado. `lock()` e `unlock()`.                    |
| **Semáforo**     | Semaphore       | Inteiro `n`: `acquire()` decrementa (espera se 0), `release()` incrementa. |
| **Monitor**      | Monitor         | Construção de alto-nível: classe com métodos mutuamente exclusivos. |
| **Variável de condição** | Condition variable | Permite a uma thread esperar uma condição e ser acordada. |
| **Spinlock**     | Spinlock        | Mutex que faz *busy-wait* em vez de bloquear. Para esperas muito curtas. |
| **Barreira**     | Barrier         | Faz N threads esperarem todas até a última chegar.                |

### Semáforos — Dijkstra (1965)

Inventados por Edsger Dijkstra. Operações originais:
- **P()** (do holandês *proberen*, "tentar") — hoje `acquire()` ou `wait()`.
- **V()** (*verhogen*, "incrementar") — hoje `release()` ou `signal()`.

Tipos:
- **Binary semaphore** (`n=1`) — equivalente a mutex.
- **Counting semaphore** (`n>1`) — útil para limitar acesso a *N* recursos
  iguais (ex.: 3 impressoras → semáforo inicializado a 3).

No teu código:
```java
private final Semaphore mutex = new Semaphore(1, true);
```
é um semáforo binário **justo** (*fair*) — o `true` garante que quem
espera há mais tempo tem prioridade, evitando *starvation* localizada.

### Deadlock — o pesadelo

**Deadlock** (impasse) é quando dois ou mais processos esperam
mutuamente e ficam todos bloqueados para sempre.

Existem **4 condições necessárias** (Coffman, 1971), todas têm de
estar presentes:
1. **Mutual exclusion** — recursos não são partilháveis.
2. **Hold and wait** — processo segura um recurso enquanto pede outro.
3. **No preemption** — recursos só são libertados voluntariamente.
4. **Circular wait** — existe um ciclo de espera (A espera B, B espera C, C espera A).

Estratégias:
- **Prevenção** (*prevention*) — desenhar o sistema para uma das 4 condições nunca acontecer.
- **Evasão** (*avoidance*) — algoritmo do banqueiro (Dijkstra novamente).
- **Detecção e recuperação** — deixa acontecer, depois desfaz.
- **Avestruz** (*ostrich algorithm*) — ignora (é o que Linux/Windows fazem para a maioria dos casos).

### Problemas clássicos para memorizar

- **Producer-Consumer** — produtor enche um buffer, consumidor esvazia.
  É **exactamente** o que a tua `MessageBus` modela.
- **Readers-Writers** — vários leitores ok ao mesmo tempo, mas
  escritores são exclusivos.
- **Dining Philosophers** — 5 filósofos, 5 garfos, ilustra o deadlock
  com elegância.

---

## 11. Item 3 — Alternância da CPU

A **alternância da CPU** (*CPU switching* / *context switching*) é
exactamente o que o Round Robin demonstra: a CPU alterna ciclicamente
entre processos. No teu código, isto é visível em três pontos:

- `RoundRobinScheduler.run()` — o loop que retira da fila, executa, recoloca.
- `Dispatcher.dispatch()` — efectua a troca em si.
- `CPU.run(quantum)` — executa por exactamente o quantum (ou até acabar).

No relatório final, o contador `Trocas de contexto` é o teu indicador
quantitativo desta alternância. Mostrar esse número e relacioná-lo com o
quantum é uma boa demonstração: quantum menor → mais trocas → mais
*overhead*. Experimentem mudar `quantum = 1` e `quantum = 10` e
mostrem ao docente a diferença.

---

## 12. Item 4 — Filas de mensagens

Uma **message queue** é uma estrutura de dados FIFO onde processos
(ou threads) depositam mensagens para outros consumirem. É o coração da
arquitectura *producer-consumer*.

Propriedades a saber:
- **Bounded** vs **unbounded** — capacidade máxima ou ilimitada.
- **Blocking** vs **non-blocking** — `put` espera se cheio? `get` espera se vazio?
- **Síncrona** vs **assíncrona** — o produtor espera o consumidor receber?

### Em Java — `java.util.concurrent`

Java tem suporte de primeira classe para isto através do pacote
`java.util.concurrent`:

| Classe                 | Para que serve                                                |
|------------------------|---------------------------------------------------------------|
| `BlockingQueue`        | Interface base (FIFO, *blocking*)                             |
| `LinkedBlockingQueue`  | Implementação ilimitada (a que usas)                          |
| `ArrayBlockingQueue`   | Implementação com capacidade fixa                             |
| `PriorityBlockingQueue`| FIFO mas ordenada por prioridade                              |
| `SynchronousQueue`     | Capacidade 0; transferência directa (*rendezvous*)            |
| `Semaphore`            | Semáforo de contagem                                          |
| `ReentrantLock`        | Mutex *reentrant* (a mesma thread pode dar `lock()` aninhado) |
| `AtomicInteger`        | Inteiro com operações atómicas (*lock-free*)                  |

A tua `Thread-Consumidor-Mensagens` é uma thread *daemon* (`setDaemon(true)`),
o que significa que **morre automaticamente** quando todas as threads
não-daemon (incluindo `main`) terminam. Boa prática para tarefas de fundo.

---

## 13. Item 5 — Memória RAM partilhada

**Shared memory** é o mecanismo de IPC mais rápido: os processos têm,
no seu mapa de memória virtual, um mesmo segmento físico mapeado. Ler e
escrever é tão rápido como aceder a memória normal — não há *system
calls* a cada operação.

Em S.O. reais:
- **POSIX**: `shm_open` + `mmap`.
- **System V**: `shmget` + `shmat`.
- **Linux**: `/dev/shm` (tmpfs).
- **Windows**: `CreateFileMapping` + `MapViewOfFile`.

O preço a pagar é que **a coordenação é por tua conta**. Daí o teu
`SharedMemory.escrever()` proteger tudo com um semáforo. Sem isso,
duas threads a escrever no `log` (`ArrayList`) podiam causar
`ConcurrentModificationException` ou corromper a estrutura.

Pormenor técnico: o `AtomicInteger` em si **já é seguro** para
incrementos concorrentes (usa instruções **CAS** — *Compare-And-Swap* —
do CPU). O semáforo no teu código existe para proteger o `ArrayList` e
para tornar a operação *escrita + log* atómica no conjunto. Bom design.

---

## 14. Análise do código

| Ficheiro                  | Conceito teórico que materializa                        |
|---------------------------|---------------------------------------------------------|
| `ProcessState.java`       | Estados do ciclo de vida do processo (figura clássica)  |
| `Process.java`            | Process Control Block (PCB) simplificado                |
| `ReadyQueue.java`         | Ready queue + sincronização via `ReentrantLock`         |
| `CPU.java`                | Recurso "CPU" (mono-núcleo)                             |
| `Dispatcher.java`         | Mecanismo de context switch (alternância)               |
| `RoundRobinScheduler.java`| Algoritmo de escalonamento Round Robin                  |
| `Main.SharedMemory`       | Item 5 (RAM) + Item 2 (semáforo)                        |
| `Main.MessageBus`         | Item 1 (IPC) + Item 4 (queue + thread)                  |
| `Thread-Consumidor`       | Thread real concorrente; gera contenção real            |

### Pontos a destacar oralmente

- O `Dispatcher` agora não conta o 1.º despacho como troca: isto é
  tecnicamente correcto, porque uma troca implica retirar **alguém**.
- O `Semaphore(1, true)` é **justo** (FIFO de quem espera). Sem `true`
  o JVM podia entregar o semáforo a uma thread que acabou de pedir,
  causando *thread starvation*.
- O `LinkedBlockingQueue` é *thread-safe* sem locks explícitos da nossa
  parte (usa dois locks internos, *takeLock* e *putLock*).
- A simulação usa `Thread.sleep(50)` em cada tick só para o output ser
  legível humano; podes baixar para 0 e a lógica continua certa.

---

## 15. VirtualBox, Mandriva e Windows

### Porquê uma VM?

Uma **virtual machine** é um computador simulado em software por um
**hypervisor**. O VirtualBox é um hypervisor de **tipo 2** (corre dentro
de um S.O. anfitrião). Hypervisors de **tipo 1** (Xen, ESXi, Hyper-V)
correm directamente sobre o hardware.

Vantagens para o laboratório:
- Permite ter **Mandriva** (Linux) e **Windows** em simultâneo sem dual-boot.
- Snapshots — voltas atrás se partires algo.
- Isolamento — experiências perigosas não afectam a máquina real.

### Comandos essenciais para a defesa

Em **Linux** (Mandriva):
- `ps -ef` — listar processos.
- `top` ou `htop` — monitor em tempo real (vês a CPU, prioridades, *nice* values).
- `nice` e `renice` — mudar prioridade.
- `kill -SIGTERM <pid>` — enviar sinal a um processo.
- `vmstat`, `pidstat` — estatísticas de escalonamento.
- `cat /proc/<pid>/status` — ler o PCB em texto.
- `chrt` — manipular política de scheduling de uma thread.

Em **Windows**:
- Gestor de Tarefas (`taskmgr`) — equivalente visual ao top.
- `tasklist` — listar processos no terminal.
- `taskkill /PID <pid>` — terminar.
- Process Explorer (Sysinternals) — versão profissional do gestor.

Mostrar uma destas ferramentas durante a defesa, a correr o teu
programa Java, é um *plus*.

---

## 16. Glossário

| Português                    | Inglês                       | Significado curto                                 |
|------------------------------|------------------------------|---------------------------------------------------|
| Processo                     | Process                      | Programa em execução                              |
| Linha de execução / Thread   | Thread                       | Unidade leve de execução                          |
| Escalonador                  | Scheduler                    | Decide quem usa a CPU                             |
| Despachante                  | Dispatcher                   | Faz a troca de contexto                           |
| Fila de prontos              | Ready queue                  | Fila de processos READY                           |
| Quantum / Fatia de tempo     | Time quantum / Time slice    | Período máximo por turno                          |
| Troca de contexto            | Context switch               | Trocar processo na CPU                            |
| Preempção                    | Preemption                   | Forçar saída da CPU                               |
| Bloco de controlo de processo| Process Control Block (PCB)  | Estrutura do kernel com o estado                  |
| Burst de CPU                 | CPU burst                    | Período contínuo a usar CPU                       |
| Tempo de retorno             | Turnaround time              | Conclusão − Chegada                               |
| Tempo de espera              | Waiting time                 | Tempo em READY                                    |
| Tempo de resposta            | Response time                | Primeira execução − Chegada                       |
| Vazão                        | Throughput                   | Processos/segundo                                 |
| Comunicação entre processos  | Inter-Process Communication (IPC) | Mecanismos de troca de dados                  |
| Memória partilhada           | Shared memory                | Segmento mapeado em vários processos              |
| Passagem de mensagens        | Message passing              | send/receive entre processos                      |
| Fila de mensagens            | Message queue                | Buffer FIFO de mensagens                          |
| Secção crítica               | Critical section             | Código que toca recursos partilhados              |
| Exclusão mútua               | Mutual exclusion (mutex)     | Só um de cada vez                                 |
| Condição de corrida          | Race condition               | Bug por ordem inesperada                          |
| Semáforo                     | Semaphore                    | Inteiro com `acquire`/`release`                   |
| Impasse                      | Deadlock                     | Espera circular permanente                        |
| Inanição                     | Starvation                   | Processo nunca progride                           |
| Envelhecimento               | Aging                        | Aumentar prioridade com o tempo                   |
| Justo                        | Fair                         | Sem starvation                                    |
| Sobrecarga                   | Overhead                     | Tempo gasto a gerir, não a fazer trabalho útil    |

---

## 17. Perguntas de defesa

> Treina respostas curtas (2–4 frases) para cada uma destas.

**Conceituais**
1. O que é um processo e em que difere de um programa?
2. Quais são os 5 estados de um processo? Dá um exemplo de transição.
3. Diferença entre processo e thread. Quando preferes uma e quando preferes outra?
4. O que é um context switch e porque é considerado overhead?
5. Diferença entre escalonamento preemptivo e não-preemptivo.

**Sobre Round Robin**
6. Como funciona o algoritmo Round Robin?
7. Que critério usaram para escolher o quantum?
8. O que acontece se o quantum for muito pequeno? E muito grande?
9. Qual a vantagem do RR sobre o FCFS? E a desvantagem?
10. Calcula manualmente o turnaround médio para estes processos: ...

**Sobre IPC e sincronização**
11. O que é uma race condition? Mostra uma no vosso código (hipoteticamente).
12. Para que serve o semáforo na classe `SharedMemory`?
13. Diferença entre semáforo binário e contador.
14. O que é deadlock? Quais as 4 condições?
15. Diferença entre memória partilhada e passagem de mensagens.

**Sobre o vosso código**
16. Mostra-me onde está cada um dos 5 itens do enunciado.
17. Porque é que a Thread-Consumidor é uma daemon thread?
18. Porque é que `Semaphore(1, true)` em vez de `Semaphore(1)`?
19. Mudem o quantum para 1 e expliquem o resultado.
20. Como adaptariam o código para suportar prioridades?

---

## 18. Plano de estudo

### Bibliografia essencial

- **Tanenbaum, Andrew S.** — *Modern Operating Systems* (capítulos
  2 e 6). Considerado a Bíblia da área.
- **Silberschatz, Galvin, Gagne** — *Operating System Concepts*
  ("Dinosaur Book"). Alternativa muito usada em universidades.
- **Stallings, William** — *Operating Systems: Internals and Design Principles*.

### Recursos online

- Documentação Oracle de `java.util.concurrent`.
- *The Linux Kernel* — Robert Love (para quem quiser cavar o CFS).
- *Linux man pages*: `man 7 pthreads`, `man 2 fork`, `man 7 signal`,
  `man 7 sem_overview`, `man 7 shm_overview`.

### Exercícios práticos sugeridos (para semanas seguintes)

1. **Implementa SJF** reusando `CPU`, `Dispatcher`, `ReadyQueue`. Só
   precisas substituir `RoundRobinScheduler` por um que ordene a fila.
2. **Adiciona chegadas escalonadas** (`arrivalTime` diferente de 0) e
   trata correctamente.
3. **Implementa o problema produtor-consumidor** com buffer limitado
   usando dois semáforos (`empty`, `full`) + um mutex.
4. **Mede no Linux real** o teu programa com `time java Main` e com
   `/usr/bin/time -v java Main` para veres o nº real de context
   switches (a coluna *voluntary context switches*).
5. **Reescreve a comunicação** usando *pipes* do S.O. real (em C com
   `pipe()` ou em Java com `PipedInputStream`/`PipedOutputStream`).

### Antes da defesa

- [ ] Saber explicar oralmente cada um dos 5 itens do enunciado em < 30 s.
- [ ] Ter feito 2 exercícios manuais de Gantt para RR.
- [ ] Conhecer os termos em inglês desta tabela do glossário.
- [ ] Saber o que muda se mudares o quantum (e ter testado).
- [ ] Ser capaz de mostrar o `htop` ou `top` num terminal Mandriva e
      explicar o que cada coluna significa.
- [ ] Ter o código a correr em **ambas** as máquinas (Mandriva + Windows)
      antes do dia da defesa.

---

## TL;DR — síntese de uma página

O vosso trabalho usa o **algoritmo Round Robin** (preemptivo, time-sharing,
quantum fixo) para escalonar 4 processos numa CPU mono-núcleo simulada
em Java. O escalonador retira um processo da **ready queue**, o
**dispatcher** carrega-o na CPU, a CPU executa-o por `quantum=2` ticks,
e o processo regressa ao fim da fila se ainda tem trabalho.

Durante a execução, cada processo escreve numa **memória RAM
partilhada** (`SharedMemory`, protegida por um **semáforo binário
justo**) e envia **mensagens** para outros processos via uma
**BlockingQueue** chamada `MessageBus`. Em paralelo, uma **thread
consumidora** (daemon) drena essa fila e também escreve na RAM,
gerando **contenção real** sobre o semáforo — o que justifica a sua
existência.

Assim, num só programa, ficam demonstrados em conjunto:
**(1)** IPC por mensagens, **(2)** sincronização por semáforo, **(3)**
alternância da CPU por Round Robin, **(4)** fila de mensagens com
threads, e **(5)** memória RAM partilhada. Tudo escrito em Java, portanto
o mesmo `.jar` corre em **Mandriva Linux** e em **Windows** sem
modificações — o que satisfaz a parte de instalação das duas VMs em
VirtualBox.

> *Bom estudo, e bom trabalho na defesa.*
