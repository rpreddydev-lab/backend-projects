package com.corejava.concurrency;

import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;

/**
 * INTERVIEW TOPIC: Concurrency Primitives
 *
 * Covers: synchronized, volatile, ReentrantLock, Atomic classes,
 *         CountDownLatch, CyclicBarrier, Semaphore, ThreadPoolExecutor, deadlock.
 */
public class ConcurrencyPrimitivesDemo {

    // =======================================================================
    // 1. synchronized vs volatile
    // =======================================================================

    // volatile — guarantees VISIBILITY across threads (happens-before)
    //          — does NOT guarantee atomicity for compound operations (e.g., i++)
    private volatile boolean running = true;

    public void stopLoop() {
        running = false; // write visible to all threads immediately
    }

    // i++ is NOT atomic even with volatile: it's READ + INCREMENT + WRITE
    // Use AtomicInteger for compound operations
    private volatile int counterBad = 0;
    public void incrementBad() { counterBad++; } // RACE CONDITION

    // synchronized — guarantees BOTH visibility AND atomicity
    // Every object has a monitor (intrinsic lock); only one thread can hold it
    private int counter = 0;
    public synchronized void increment() { counter++; } // thread-safe
    public synchronized int getCounter() { return counter; }

    // synchronized on a specific lock object (finer granularity)
    private final Object lock = new Object();
    public void updateState() {
        synchronized (lock) {
            // critical section — only one thread at a time
        }
    }

    // =======================================================================
    // 2. ReentrantLock — more control than synchronized
    // =======================================================================
    private final ReentrantLock reentrantLock = new ReentrantLock(/* fair= */ true);
    private int balance = 1000;

    public boolean transferWithTimeout(int amount) throws InterruptedException {
        // tryLock with timeout — avoid blocking forever (deadlock prevention)
        if (reentrantLock.tryLock(500, TimeUnit.MILLISECONDS)) {
            try {
                if (balance >= amount) {
                    balance -= amount;
                    return true;
                }
                return false;
            } finally {
                reentrantLock.unlock(); // MUST unlock in finally
            }
        }
        return false; // could not acquire lock in time
    }

    // lockInterruptibly — thread can be interrupted while waiting for lock
    public void interruptibleLock() throws InterruptedException {
        reentrantLock.lockInterruptibly();
        try {
            // do work
        } finally {
            reentrantLock.unlock();
        }
    }

    // ReadWriteLock — multiple readers OR one writer
    private final ReadWriteLock rwLock = new ReentrantReadWriteLock();
    private String sharedData = "initial";

    public String readData() {
        rwLock.readLock().lock();   // multiple readers allowed simultaneously
        try {
            return sharedData;
        } finally {
            rwLock.readLock().unlock();
        }
    }

    public void writeData(String data) {
        rwLock.writeLock().lock();  // exclusive — blocks all readers and writers
        try {
            sharedData = data;
        } finally {
            rwLock.writeLock().unlock();
        }
    }

    // =======================================================================
    // 3. Atomic classes — lock-free thread safety via CAS
    // =======================================================================
    private final AtomicInteger atomicCounter = new AtomicInteger(0);
    private final AtomicLong    atomicLong    = new AtomicLong(0);
    private final AtomicBoolean atomicFlag    = new AtomicBoolean(false);

    public void atomicDemo() {
        // CAS: compare current value to expected, only set if match — no lock needed
        int newVal = atomicCounter.incrementAndGet();  // i++, thread-safe
        int prev   = atomicCounter.getAndIncrement();  // read then increment
        int result = atomicCounter.addAndGet(10);      // add delta

        // compareAndSet — conditional update
        boolean updated = atomicCounter.compareAndSet(/* expected= */ 10, /* newValue= */ 0);

        // AtomicReference — CAS on object references
        AtomicReference<String> ref = new AtomicReference<>("old");
        ref.compareAndSet("old", "new"); // replaces only if current is "old"

        // LongAdder — better than AtomicLong for high-contention counters
        // Internally uses multiple cells (striped) to reduce CAS contention
        LongAdder adder = new LongAdder();
        adder.increment();
        long sum = adder.sum(); // sum of all cells
    }

    // =======================================================================
    // 4. CountDownLatch — wait for N tasks to complete (one-shot)
    // =======================================================================
    public void countDownLatchDemo() throws InterruptedException {
        int numTasks = 5;
        CountDownLatch latch = new CountDownLatch(numTasks);

        for (int i = 0; i < numTasks; i++) {
            int taskId = i;
            Thread.ofVirtual().start(() -> {
                try {
                    Thread.sleep(100); // simulate work
                    System.out.println("Task " + taskId + " done");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    latch.countDown(); // decrements counter
                }
            });
        }

        latch.await();               // blocks until count reaches 0
        // latch.await(5, TimeUnit.SECONDS); // with timeout
        System.out.println("All tasks finished");
        // CountDownLatch is NOT reusable — use CyclicBarrier for repeated barriers
    }

    // =======================================================================
    // 5. CyclicBarrier — N threads wait for each other, then all proceed
    // =======================================================================
    public void cyclicBarrierDemo() throws Exception {
        int parties = 3;
        CyclicBarrier barrier = new CyclicBarrier(parties,
                () -> System.out.println("=== All threads at barrier ==="));  // optional runnable

        for (int i = 0; i < parties; i++) {
            int id = i;
            Thread.ofVirtual().start(() -> {
                try {
                    System.out.println("Thread " + id + " doing phase 1");
                    Thread.sleep((id + 1) * 50L);
                    barrier.await(); // waits here until ALL 3 arrive
                    System.out.println("Thread " + id + " doing phase 2");
                } catch (Exception e) {
                    Thread.currentThread().interrupt();
                }
            });
        }
        // CyclicBarrier IS reusable — reset() resets it to initial state
        // Use case: parallel computation in phases (each phase starts only when all finish previous)
    }

    // =======================================================================
    // 6. Semaphore — limit concurrent access to a resource
    // =======================================================================
    private final Semaphore semaphore = new Semaphore(3); // max 3 concurrent

    public void semaphoreDemo() throws InterruptedException {
        // Simulate connection pool of 3
        semaphore.acquire();     // block if no permits available
        try {
            System.out.println("Using shared resource");
        } finally {
            semaphore.release(); // always release — put in finally
        }

        // tryAcquire — non-blocking
        if (semaphore.tryAcquire()) {
            try { /* use resource */ } finally { semaphore.release(); }
        } else {
            System.out.println("Resource busy — try later");
        }
    }

    // =======================================================================
    // 7. ThreadPoolExecutor — fine-grained control over thread pools
    // =======================================================================
    public ExecutorService createCustomThreadPool() {
        int corePoolSize    = 5;   // always-alive threads
        int maxPoolSize     = 20;  // max threads when queue is full
        long keepAliveTime  = 60L; // idle extra threads kept alive for
        TimeUnit unit       = TimeUnit.SECONDS;
        BlockingQueue<Runnable> workQueue = new LinkedBlockingQueue<>(100); // bounded queue

        return new ThreadPoolExecutor(
                corePoolSize, maxPoolSize, keepAliveTime, unit, workQueue,
                new ThreadPoolExecutor.CallerRunsPolicy() // rejection: run in caller's thread
                // Other policies: AbortPolicy (throws), DiscardPolicy, DiscardOldestPolicy
        );
    }

    // Execution flow:
    // 1. If active threads < corePoolSize → create new thread
    // 2. If active threads >= corePoolSize → put in queue
    // 3. If queue is full AND active threads < maxPoolSize → create new thread
    // 4. If queue is full AND active threads == maxPoolSize → apply rejection policy

    // =======================================================================
    // 8. Deadlock — conditions and prevention
    // =======================================================================
    private final Object lockA = new Object();
    private final Object lockB = new Object();

    public void deadlockDemo() {
        // Thread 1: acquires lockA, then tries lockB
        Thread t1 = new Thread(() -> {
            synchronized (lockA) {
                System.out.println("T1 has lockA, waiting for lockB");
                try { Thread.sleep(50); } catch (InterruptedException e) {}
                synchronized (lockB) { System.out.println("T1 has both locks"); }
            }
        });

        // Thread 2: acquires lockB, then tries lockA → DEADLOCK
        Thread t2 = new Thread(() -> {
            synchronized (lockB) {
                System.out.println("T2 has lockB, waiting for lockA");
                try { Thread.sleep(50); } catch (InterruptedException e) {}
                synchronized (lockA) { System.out.println("T2 has both locks"); }
            }
        });

        t1.start(); t2.start();
        // t1 and t2 wait for each other forever
    }

    // PREVENTION STRATEGIES:
    // 1. Lock ordering — always acquire locks in the SAME order across all threads
    // 2. tryLock with timeout — back off and retry if can't get all locks
    // 3. Use single lock (coarser granularity) when possible
    // 4. Use higher-level constructs (java.util.concurrent) instead of raw synchronized

    public void preventDeadlock() throws InterruptedException {
        // GOOD: always acquire lockA first, then lockB — consistent order
        Thread t1 = new Thread(() -> {
            synchronized (lockA) {
                synchronized (lockB) { System.out.println("T1 ok"); }
            }
        });
        Thread t2 = new Thread(() -> {
            synchronized (lockA) { // SAME order: lockA first
                synchronized (lockB) { System.out.println("T2 ok"); }
            }
        });
        t1.start(); t2.start();
    }

    // =======================================================================
    // 9. Virtual Threads (Java 21) — Project Loom
    // =======================================================================
    public void virtualThreadsDemo() throws InterruptedException {
        // Traditional: platform thread = OS thread (expensive, ~1MB stack)
        // Virtual thread: mounted on carrier (platform) thread; parked when blocking I/O

        // Create virtual thread
        Thread vt = Thread.ofVirtual().start(() -> System.out.println("Virtual thread!"));
        vt.join();

        // Virtual thread factory
        ThreadFactory factory = Thread.ofVirtual().factory();
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        executor.submit(() -> System.out.println("Task on virtual thread"));
        executor.shutdown();
        executor.awaitTermination(5, TimeUnit.SECONDS);

        // Key point: virtual threads SHINE for I/O-bound tasks (DB calls, HTTP calls)
        // They do NOT help for CPU-bound tasks (carrier thread still occupied)
        // Avoid synchronized blocks in virtual threads (pins carrier thread)
        // Use ReentrantLock instead of synchronized in virtual thread code
    }
}
