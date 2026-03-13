# 07 — Spring Scheduling Masterclass

## What Is This Project?

A Spring Boot application that demonstrates **every major approach to task scheduling and asynchronous execution** available in the Spring ecosystem. It covers simple annotation-based `@Scheduled` tasks, programmatic dynamic scheduling via `TaskScheduler`, production-grade clustered scheduling with **Quartz Scheduler**, and non-blocking background execution with `@Async`. Every job execution is persisted to a `JobExecutionLog` table for full observability, and every feature is controllable through a REST API.

---

## Why Does It Exist?

Scheduling is one of the most misused features in Spring. Developers reach for `@Scheduled` without understanding that:
- `fixedRate` vs `fixedDelay` have very different behaviour under load
- By default Spring only gives you **one thread** for all scheduled tasks
- You cannot stop or reschedule a `@Scheduled` task at runtime without restarting the app
- In a multi-pod Kubernetes deployment every pod fires its own `@Scheduled` — you need Quartz with a JDBC store to get cluster-safe, single-execution semantics

| Common Problem | Solution Shown Here |
|---|---|
| All `@Scheduled` methods block each other | `SchedulingConfig` configures a dedicated `ThreadPoolTaskScheduler` |
| `fixedRate` vs `fixedDelay` confusion | Side-by-side implementations with explanation in `FixedSchedulerService` |
| Can't change schedule without redeploying | `DynamicSchedulerService` adds/removes tasks at runtime via REST |
| Scheduled jobs run on every pod in a cluster | Quartz with JDBC job store — only one node fires each trigger |
| No visibility into job execution history | `JobExecutionLog` entity — every run recorded with start/end/status |
| `@Async` void exceptions are silently swallowed | `AsyncUncaughtExceptionHandler` in `AsyncConfig` |
| Quartz jobs can't access Spring beans | `SpringBeanJobFactory` auto-wires dependencies into every `Job` class |

---

## How Is It Implemented?

```
REST Request                      H2 Database
     │                                 │
     ▼                                 │
ScheduleController ──► ScheduledTaskManagementService
QuartzController   ──► QuartzSchedulerService ──► Quartz Scheduler ──► ReportGenerationJob
                                                                    ──► DataCleanupJob
     ▼
AsyncController    ──► AsyncTaskService (@Async thread pool)

Spring container   ──► FixedSchedulerService (@Scheduled fixedRate / fixedDelay / cron)

DynamicSchedulerService ──► TaskScheduler (CronTrigger / PeriodicTrigger)
                                                │
                                       ScheduledFuture registry (ConcurrentHashMap)

All jobs ──► JobAuditService ──► JobExecutionLogRepository ──► H2
```

### Layer walkthrough

1. **`FixedSchedulerService`** — The three core `@Scheduled` trigger types in one class. Each method writes a `JobExecutionLog` record at start and completion so you can compare actual run cadences in the database.

2. **`DynamicSchedulerService`** — Wraps Spring's `TaskScheduler`. Keeps a `ConcurrentHashMap<String, ScheduledFuture<?>>` of running tasks. You can `POST /api/schedules` to add a task, `POST /api/schedules/{id}/disable` to stop it, and `PUT /api/schedules/{id}` to reschedule it — all without touching the code.

3. **Quartz layer** — `QuartzConfig` defines `JobDetail` and `Trigger` beans that Spring Boot auto-registers. `QuartzSchedulerService` wraps the raw `Scheduler` API for programmatic operations. `ReportGenerationJob` (stateless) and `DataCleanupJob` (stateful — `@PersistJobDataAfterExecution`) show both patterns.

4. **`AsyncTaskService`** — Fire-and-forget (`@Async void`) and async-with-result (`@Async CompletableFuture<T>`). `AsyncConfig` configures a dedicated `ThreadPoolTaskExecutor` and registers an `AsyncUncaughtExceptionHandler`.

5. **`JobAuditService` / `JobExecutionLog`** — Cross-cutting audit layer. Every job implementation calls `JobExecutionLog.start(...)` and `audit.complete()` / `audit.fail(...)` so a full execution history is visible via `GET /api/audit`.

---

## Table of Contents

- [Technology Stack](#technology-stack)
- [Project Structure](#project-structure)
- [Core Concepts](#core-concepts)
  - [1. @Scheduled — Fixed Rate](#1-scheduled--fixed-rate)
  - [2. @Scheduled — Fixed Delay](#2-scheduled--fixed-delay)
  - [3. @Scheduled — Cron Expressions](#3-scheduled--cron-expressions)
  - [4. Thread Pool Configuration](#4-thread-pool-configuration)
  - [5. Dynamic Scheduling with TaskScheduler](#5-dynamic-scheduling-with-taskscheduler)
  - [6. @Async — Fire-and-Forget](#6-async--fire-and-forget)
  - [7. @Async — CompletableFuture](#7-async--completablefuture)
  - [8. AsyncUncaughtExceptionHandler](#8-asyncuncaughtexceptionhandler)
  - [9. Quartz — JobDetail & Trigger Beans](#9-quartz--jobdetail--trigger-beans)
  - [10. Quartz — Stateful Jobs](#10-quartz--stateful-jobs)
  - [11. Quartz — Runtime Scheduling via REST](#11-quartz--runtime-scheduling-via-rest)
  - [12. Job Execution Audit Log](#12-job-execution-audit-log)
- [REST API Reference](#rest-api-reference)
- [Running the Application](#running-the-application)
- [Running the Tests](#running-the-tests)
- [Configuration Reference](#configuration-reference)
- [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Version | Purpose |
|---|---|---|
| Spring Boot | 3.2.3 | Framework foundation |
| Spring Scheduling | Built-in | `@Scheduled`, `TaskScheduler` |
| Spring Async | Built-in | `@Async`, `CompletableFuture` |
| Quartz Scheduler | 2.3.x (via `spring-boot-starter-quartz`) | Clusterable JDBC-backed scheduling |
| Spring Data JPA | Built-in | `JobExecutionLog` + `ScheduledTaskConfig` persistence |
| H2 Database | 2.x | Embedded DB (Quartz tables created automatically) |
| Lombok | 1.18.x | Boilerplate reduction |
| JUnit 5 + Mockito | Built-in | Unit tests |
| Awaitility | 4.x | Testing async/scheduled tasks |

---

## Project Structure

```
07-spring-scheduling-masterclass/
├── src/main/java/com/scheduling/masterclass/
│   ├── SchedulingMasterApplication.java       # @SpringBootApplication, @EnableScheduling, @EnableAsync
│   ├── config/
│   │   ├── AsyncConfig.java                   # ThreadPoolTaskExecutor + AsyncUncaughtExceptionHandler
│   │   ├── QuartzConfig.java                  # JobDetail + Trigger beans auto-registered with Quartz
│   │   └── SchedulingConfig.java              # ThreadPoolTaskScheduler for @Scheduled tasks
│   ├── controller/
│   │   ├── ScheduleController.java            # CRUD REST API for dynamic tasks (/api/schedules)
│   │   ├── QuartzController.java              # REST API for Quartz jobs (/api/quartz)
│   │   └── JobAuditController.java            # Query execution history (/api/audit)
│   ├── domain/
│   │   ├── JobExecutionLog.java               # Entity: task name, status, start/end time, error
│   │   └── ScheduledTaskConfig.java           # Entity: dynamic task config (name, trigger, cron)
│   ├── quartz/
│   │   ├── DataCleanupJob.java                # Stateful Quartz job (@PersistJobDataAfterExecution)
│   │   ├── ReportGenerationJob.java           # Stateless Quartz job (implements Job)
│   │   └── QuartzSchedulerService.java        # Wraps Quartz Scheduler API (schedule/cancel/pause/resume)
│   ├── repository/
│   │   ├── JobExecutionLogRepository.java     # Spring Data JPA
│   │   └── ScheduledTaskConfigRepository.java # Spring Data JPA
│   └── service/
│       ├── AsyncTaskService.java              # @Async void + CompletableFuture<T>
│       ├── DynamicSchedulerService.java       # TaskScheduler + ScheduledFuture registry
│       ├── FixedSchedulerService.java         # @Scheduled fixedRate / fixedDelay / cron
│       ├── JobAuditService.java               # Cross-cutting audit helper
│       └── ScheduledTaskManagementService.java # Business logic for task CRUD
└── src/test/java/com/scheduling/masterclass/
    ├── SchedulingIntegrationTest.java         # Full-context Awaitility integration test
    ├── controller/
    │   ├── ScheduleControllerTest.java        # @WebMvcTest for dynamic scheduling API
    │   └── JobAuditControllerTest.java        # @WebMvcTest for audit API
    └── service/
        ├── FixedSchedulerServiceTest.java     # Tests @Scheduled trigger types
        ├── DynamicSchedulerServiceTest.java   # Tests add/cancel/reschedule
        ├── AsyncTaskServiceTest.java          # Tests @Async execution + error handling
        ├── JobAuditServiceTest.java           # Tests audit recording
        └── quartz/QuartzSchedulerServiceTest.java  # Tests Quartz job scheduling
```

---

## Core Concepts

### 1. @Scheduled — Fixed Rate

`fixedRate` fires the next execution **N milliseconds after the previous _start_**. If the task takes longer than the interval, the next execution is queued immediately (no skipping, but potentially piling up in the thread pool queue).

```java
// FixedSchedulerService.java
@Scheduled(fixedRateString   = "${scheduling.fixed-rate.interval-ms:10000}",
           initialDelayString = "${scheduling.initial-delay-ms:5000}")
public void fixedRateTask() {
    JobExecutionLog audit = JobExecutionLog.start("fixed-rate-task",
            Thread.currentThread().getName());
    logRepository.save(audit);
    try {
        log.info("[fixedRate] execution #{}", fixedRateCounter.incrementAndGet());
        Thread.sleep(100); // simulate work
        audit.complete();
    } catch (Exception e) {
        audit.fail(e.getMessage());
    } finally {
        logRepository.save(audit);
    }
}
```

**Key points:**
- `fixedRateString` reads from `application.properties` — the interval is configurable without recompiling
- `initialDelayString` delays the first run so the application has time to fully start up
- The execution time is recorded in `JobExecutionLog` — you can query the DB to see the actual interval between start times

**Timeline:** `|──task(100ms)──|─────9900ms pause─────|──task(100ms)──|`

---

### 2. @Scheduled — Fixed Delay

`fixedDelay` waits **N milliseconds after the previous _completion_**. This guarantees sequential, non-overlapping execution.

```java
@Scheduled(fixedDelayString  = "${scheduling.fixed-delay.interval-ms:10000}",
           initialDelayString = "${scheduling.initial-delay-ms:5000}")
public void fixedDelayTask() {
    // ...same audit pattern...
    Thread.sleep(200); // simulate work
    // actual period = 200ms work + 10000ms delay = 10200ms
}
```

**vs fixedRate:**

| | fixedRate | fixedDelay |
|---|---|---|
| Clock starts from | Previous _start_ | Previous _end_ |
| Overlap possible? | Yes (if task > interval) | No — always sequential |
| Use case | Polling / heartbeats | Sequential processing |

---

### 3. @Scheduled — Cron Expressions

Spring uses **6-field cron** (Unix cron has 5 fields — Spring adds a **seconds** field at the front):

```
Format:  second  minute  hour  day-of-month  month  day-of-week
Example: "0      *       *     *             *      *"
         └─ at second 0 of every minute
```

```java
@Scheduled(cron = "${scheduling.cron.expression:0 * * * * *}",
           zone = "UTC")
public void cronTask() {
    log.info("[cron] execution #{} at {}", cronCounter.incrementAndGet(), Instant.now());
}
```

**Common patterns:**

| Expression | Meaning |
|---|---|
| `0 * * * * *` | Every minute at :00 seconds |
| `0 0 * * * *` | Every hour at :00:00 |
| `0 0 9 * * MON-FRI` | 09:00 weekdays |
| `0 0/5 8-17 * * MON-FRI` | Every 5 minutes, 8am–5pm weekdays |
| `0 0 0 1 * *` | Midnight on the 1st of every month |
| `@midnight` | Spring alias for `0 0 0 * * *` |

---

### 4. Thread Pool Configuration

By default, Spring creates a **single-threaded** executor for all `@Scheduled` tasks. If one task hangs, all others are blocked. The fix:

```java
// SchedulingConfig.java
@Configuration
public class SchedulingConfig implements SchedulingConfigurer {

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(10);
        scheduler.setThreadNamePrefix("scheduled-");
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(30);
        scheduler.initialize();
        registrar.setTaskScheduler(scheduler);
    }
}
```

```java
// AsyncConfig.java — separate pool for @Async
@Bean(name = "taskExecutor")
public Executor getAsyncExecutor() {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(4);
    executor.setMaxPoolSize(10);
    executor.setQueueCapacity(100);
    executor.setThreadNamePrefix("async-task-");
    executor.setWaitForTasksToCompleteOnShutdown(true);
    executor.setAwaitTerminationSeconds(30);
    executor.initialize();
    return executor;
}
```

**Why two separate pools?** Scheduled tasks and async tasks have different load profiles. Keeping them separate prevents async bursts from starving scheduled tasks.

---

### 5. Dynamic Scheduling with TaskScheduler

`@Scheduled` is static — you can't change the interval without restarting. `TaskScheduler` is programmatic: you get a `ScheduledFuture<?>` that you can cancel.

```java
// DynamicSchedulerService.java
private final TaskScheduler                   taskScheduler;
private final Map<String, ScheduledFuture<?>> futures = new ConcurrentHashMap<>();

public void schedule(ScheduledTaskConfig config) {
    cancelIfRunning(config.getTaskName()); // cancel existing task with same name

    Runnable task = buildRunnable(config);

    ScheduledFuture<?> future = switch (config.getTriggerType()) {
        case FIXED_RATE -> {
            PeriodicTrigger trigger = new PeriodicTrigger(
                    Duration.ofMillis(config.getIntervalMs()));
            trigger.setFixedRate(true);
            yield taskScheduler.schedule(task, trigger);
        }
        case FIXED_DELAY -> {
            PeriodicTrigger trigger = new PeriodicTrigger(
                    Duration.ofMillis(config.getIntervalMs()));
            trigger.setFixedRate(false);
            yield taskScheduler.schedule(task, trigger);
        }
        case CRON -> taskScheduler.schedule(task, new CronTrigger(config.getCronExpression()));
    };

    futures.put(config.getTaskName(), future);
}

public boolean cancel(String taskName) {
    ScheduledFuture<?> f = futures.remove(taskName);
    return f != null && f.cancel(false); // false = don't interrupt if running
}
```

**`@PreDestroy` shutdown:**
```java
@PreDestroy
public void cancelAll() {
    futures.values().forEach(f -> f.cancel(false));
    futures.clear();
    log.info("All dynamic tasks cancelled on shutdown");
}
```

---

### 6. @Async — Fire-and-Forget

`@Async` on a void method offloads work to the thread pool and returns immediately. The caller's thread is never blocked.

```java
// AsyncTaskService.java
@Async("taskExecutor")
public void fireAndForget(String payload) {
    log.info("[async:void] processing '{}' on thread {}", payload,
            Thread.currentThread().getName());
    // runs on "async-task-N" thread — NOT the caller's thread
    Thread.sleep(50);
}
```

**Critical rule:** `@Async` only works when called through the Spring proxy, not from within the same class. If you call `this.fireAndForget(...)` from another method in the same bean, the call is **not** asynchronous.

---

### 7. @Async — CompletableFuture

When you need the result of an async computation:

```java
@Async("taskExecutor")
public CompletableFuture<String> processAsync(String input) {
    Thread.sleep(50); // non-blocking from caller's perspective
    return CompletableFuture.completedFuture("Processed: " + input.toUpperCase());
}

// Caller:
CompletableFuture<String> future = asyncTaskService.processAsync("hello");
String result = future.get(5, TimeUnit.SECONDS); // blocks caller for at most 5s
// or: future.thenApply(r -> ...).thenAccept(r -> ...); // non-blocking chain
```

**Exception propagation with `CompletableFuture`:**
```java
@Async("taskExecutor")
public CompletableFuture<String> failingTask(String input) {
    return CompletableFuture.failedFuture(
            new RuntimeException("Intentional failure for: " + input));
    // caller sees exception via future.get() → ExecutionException
}
```

---

### 8. AsyncUncaughtExceptionHandler

Exceptions thrown from `@Async void` methods are **silently swallowed** unless you register a handler:

```java
// AsyncConfig.java
@Override
public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
    return (ex, method, params) ->
        log.error("[async] Uncaught exception in void @Async method '{}' with params {}: {}",
                method.getName(), Arrays.toString(params), ex.getMessage(), ex);
}
```

This handler is **only** called for `void` return type. `CompletableFuture`-returning methods propagate exceptions to the future itself — the handler is not invoked.

---

### 9. Quartz — JobDetail & Trigger Beans

Spring Boot auto-detects `JobDetail` and `Trigger` beans and registers them with the Quartz `Scheduler` at startup:

```java
// QuartzConfig.java

@Bean
public JobDetail reportGenerationJobDetail() {
    return JobBuilder.newJob(ReportGenerationJob.class)
            .withIdentity("reportGenerationJob", "reportGroup")
            .usingJobData("reportType", "DAILY_SUMMARY")  // passed to job via JobDataMap
            .storeDurably()           // job persists even without a trigger
            .build();
}

@Bean
public Trigger reportGenerationTrigger(JobDetail reportGenerationJobDetail) {
    return TriggerBuilder.newTrigger()
            .forJob(reportGenerationJobDetail)
            .withSchedule(CronScheduleBuilder.cronSchedule("0 0/5 * * * ?"))
            .build();
}
```

The `Job` implementation:
```java
// ReportGenerationJob.java
public class ReportGenerationJob implements Job {

    @Autowired  // Spring's SpringBeanJobFactory enables autowiring in Quartz jobs
    private JobAuditService auditService;

    @Override
    public void execute(JobExecutionContext context) throws JobExecutionException {
        String reportType = context.getMergedJobDataMap().getString("reportType");
        // ... generate report ...
        auditService.record("report-job", "SUCCESS");
    }
}
```

---

### 10. Quartz — Stateful Jobs

By default Quartz creates a fresh `Job` instance for each execution (stateless). To persist state between executions:

```java
// DataCleanupJob.java
@PersistJobDataAfterExecution   // saves JobDataMap back to store after execution
@DisallowConcurrentExecution    // only one instance runs at a time (cluster-safe)
public class DataCleanupJob implements Job {

    public static final String RUN_COUNT_KEY = "runCount";

    @Override
    public void execute(JobExecutionContext ctx) throws JobExecutionException {
        JobDataMap dataMap = ctx.getJobDetail().getJobDataMap();
        int runCount = dataMap.getInt(RUN_COUNT_KEY);
        runCount++;
        dataMap.put(RUN_COUNT_KEY, runCount); // persisted because of @PersistJobDataAfterExecution

        log.info("[DataCleanupJob] run #{}", runCount);
    }
}
```

**`@DisallowConcurrentExecution`** is critical in a cluster: it ensures that even if multiple nodes pick up the same trigger, only one executes at a time.

---

### 11. Quartz — Runtime Scheduling via REST

`QuartzSchedulerService` wraps the raw Quartz `Scheduler` API:

```java
// QuartzSchedulerService.java

// One-shot: run immediately
public void scheduleNow(Class<? extends Job> jobClass, String jobName, String group,
                        JobDataMap data) throws SchedulerException {
    JobDetail detail = JobBuilder.newJob(jobClass)
            .withIdentity(jobName, group)
            .usingJobData(data)
            .storeDurably()
            .build();

    Trigger trigger = TriggerBuilder.newTrigger()
            .withIdentity(jobName + "-trigger", group)
            .startNow()
            .build();

    if (scheduler.checkExists(detail.getKey())) {
        scheduler.deleteJob(detail.getKey());  // avoid duplicate key exception
    }
    scheduler.scheduleJob(detail, trigger);
}

// Recurring: cron expression
public void scheduleCron(Class<? extends Job> jobClass, String jobName, String group,
                         String cronExpression, JobDataMap data) throws SchedulerException {
    CronTrigger trigger = TriggerBuilder.newTrigger()
            .withIdentity(jobName + "-trigger", group)
            .withSchedule(CronScheduleBuilder.cronSchedule(cronExpression))
            .build();
    // ... build JobDetail and schedule ...
}

// Cancel
public boolean deleteJob(String name, String group) throws SchedulerException {
    return scheduler.deleteJob(new JobKey(name, group));
}

// Pause / Resume
public void pauseJob(String name, String group) throws SchedulerException {
    scheduler.pauseJob(new JobKey(name, group));
}
```

---

### 12. Job Execution Audit Log

Every job records its lifecycle in the `JOB_EXECUTION_LOG` table:

```java
// JobExecutionLog.java
@Entity
public class JobExecutionLog {
    @Id @GeneratedValue
    private Long id;

    private String taskName;
    private String threadName;
    private String status;       // RUNNING, SUCCESS, FAILED
    private Instant startTime;
    private Instant endTime;
    private Long durationMs;
    private String errorMessage;

    public static JobExecutionLog start(String taskName, String threadName) {
        JobExecutionLog log = new JobExecutionLog();
        log.taskName   = taskName;
        log.threadName = threadName;
        log.status     = "RUNNING";
        log.startTime  = Instant.now();
        return log;
    }

    public void complete() {
        this.status     = "SUCCESS";
        this.endTime    = Instant.now();
        this.durationMs = Duration.between(startTime, endTime).toMillis();
    }

    public void fail(String errorMessage) {
        this.status       = "FAILED";
        this.endTime      = Instant.now();
        this.durationMs   = Duration.between(startTime, endTime).toMillis();
        this.errorMessage = errorMessage;
    }
}
```

Query the audit log:
```bash
curl http://localhost:8080/api/audit?taskName=fixed-rate-task
```

---

## REST API Reference

### Dynamic Task Management (`/api/schedules`)

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/schedules` | List all task configurations |
| `GET` | `/api/schedules/active` | List names of currently running tasks |
| `GET` | `/api/schedules/{id}` | Get task config by ID |
| `POST` | `/api/schedules` | Create + schedule a new dynamic task |
| `PUT` | `/api/schedules/{id}` | Update + reschedule a task |
| `POST` | `/api/schedules/{id}/enable` | Enable a disabled task |
| `POST` | `/api/schedules/{id}/disable` | Stop and disable a running task |
| `GET` | `/api/schedules/{id}/status` | Check if task is currently active |
| `DELETE` | `/api/schedules/{id}` | Delete task config |

**Example — create a dynamic task:**
```bash
curl -X POST http://localhost:8080/api/schedules \
  -H "Content-Type: application/json" \
  -d '{
    "taskName": "inventory-sync",
    "triggerType": "FIXED_RATE",
    "intervalMs": 30000
  }'
```

**Example — create a cron task:**
```bash
curl -X POST http://localhost:8080/api/schedules \
  -H "Content-Type: application/json" \
  -d '{
    "taskName": "daily-report",
    "triggerType": "CRON",
    "cronExpression": "0 0 9 * * MON-FRI"
  }'
```

---

### Quartz Job Management (`/api/quartz`)

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/quartz/jobs` | List all scheduled Quartz job names |
| `GET` | `/api/quartz/jobs/{name}/{group}/status` | Check if a job is scheduled |
| `POST` | `/api/quartz/schedule/now` | Schedule a one-shot job immediately |
| `POST` | `/api/quartz/schedule/cron` | Schedule a recurring cron job |
| `POST` | `/api/quartz/schedule/interval` | Schedule a fixed-interval job |
| `DELETE` | `/api/quartz/jobs/{name}/{group}` | Delete a Quartz job |
| `POST` | `/api/quartz/jobs/{name}/{group}/pause` | Pause a job's trigger |
| `POST` | `/api/quartz/jobs/{name}/{group}/resume` | Resume a paused job |

**Example — schedule an immediate one-shot Quartz job:**
```bash
curl -X POST http://localhost:8080/api/quartz/schedule/now \
  -H "Content-Type: application/json" \
  -d '{
    "jobClass": "com.scheduling.masterclass.quartz.ReportGenerationJob",
    "jobName": "adhocReport",
    "group": "onDemand",
    "data": { "reportType": "ADHOC" }
  }'
```

---

### Job Audit Log (`/api/audit`)

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/audit` | List all execution records |
| `GET` | `/api/audit?taskName={name}` | Filter by task name |
| `GET` | `/api/audit?status=FAILED` | Filter by status (RUNNING/SUCCESS/FAILED) |
| `GET` | `/api/audit/{id}` | Get single execution record |
| `DELETE` | `/api/audit/cleanup` | Delete records older than 7 days |

---

## Running the Application

### Prerequisites

- Java 21
- Maven 3.9+

### Start

```bash
cd 07-spring-scheduling-masterclass
mvn spring-boot:run
```

The application starts on **port 8080** with an embedded H2 database. Quartz tables are auto-created by Spring Boot (`spring.quartz.jdbc.initialize-schema=always`).

### H2 Console

Browse the database at `http://localhost:8080/h2-console`:
- **JDBC URL:** `jdbc:h2:mem:schedulingdb`
- **Username:** `sa`
- **Password:** *(empty)*

Useful queries:
```sql
-- All job executions
SELECT * FROM JOB_EXECUTION_LOG ORDER BY START_TIME DESC;

-- Average duration per task
SELECT TASK_NAME, AVG(DURATION_MS), COUNT(*) FROM JOB_EXECUTION_LOG GROUP BY TASK_NAME;

-- Quartz trigger state
SELECT * FROM QRTZ_TRIGGERS;
SELECT * FROM QRTZ_CRON_TRIGGERS;
```

---

## Running the Tests

```bash
# All tests
mvn test

# Single test class
mvn test -Dtest=FixedSchedulerServiceTest
mvn test -Dtest=DynamicSchedulerServiceTest
mvn test -Dtest=SchedulingIntegrationTest
```

### Test strategies used

| Test | Strategy | What it verifies |
|---|---|---|
| `FixedSchedulerServiceTest` | Mockito unit test | `fixedRateTask()` records a `JobExecutionLog` entry |
| `DynamicSchedulerServiceTest` | Mockito + `MockTaskScheduler` | Schedule/cancel/reschedule behaviour |
| `AsyncTaskServiceTest` | JUnit 5 + `CompletableFuture.get()` | Async result + exception propagation |
| `QuartzSchedulerServiceTest` | Quartz in-memory + JUnit 5 | Job scheduling, status, deletion |
| `ScheduleControllerTest` | `@WebMvcTest` + MockMvc | REST API request/response |
| `SchedulingIntegrationTest` | `@SpringBootTest` + Awaitility | Waits for `@Scheduled` to fire and checks DB |

**Awaitility example:**
```java
// SchedulingIntegrationTest.java
@SpringBootTest
class SchedulingIntegrationTest {

    @Autowired
    private JobExecutionLogRepository logRepository;

    @Test
    void fixedRateTaskShouldFireWithin15Seconds() {
        await()
            .atMost(Duration.ofSeconds(15))
            .until(() -> logRepository.countByTaskName("fixed-rate-task") > 0);
    }
}
```

---

## Configuration Reference

```yaml
# src/main/resources/application.yml

spring:
  datasource:
    url: jdbc:h2:mem:schedulingdb;DB_CLOSE_DELAY=-1
  quartz:
    job-store-type: memory          # use 'jdbc' for clustered / persistent jobs
    jdbc:
      initialize-schema: always     # auto-create Quartz tables
    properties:
      org.quartz.scheduler.instanceName: SchedulingMasterScheduler
      org.quartz.scheduler.instanceId: AUTO
      org.quartz.threadPool.threadCount: 5

scheduling:
  initial-delay-ms: 5000            # delay before first @Scheduled execution
  fixed-rate:
    interval-ms: 10000              # @Scheduled fixedRate interval
  fixed-delay:
    interval-ms: 10000              # @Scheduled fixedDelay interval
  cron:
    expression: "0 * * * * *"       # @Scheduled cron — every minute
```

**For clustered Quartz (production):**
```yaml
spring:
  quartz:
    job-store-type: jdbc             # JDBC store — shared across cluster nodes
    properties:
      org.quartz.jobStore.isClustered: true
      org.quartz.jobStore.clusterCheckinInterval: 20000
      org.quartz.jobStore.dataSource: myDS
      org.quartz.jobStore.class: org.quartz.impl.jdbcjobstore.JobStoreTX
```

---

## Key Learning Points

| Concept | Where to look | The insight |
|---|---|---|
| `fixedRate` vs `fixedDelay` | `FixedSchedulerService.java` | Rate = from start; Delay = from end |
| Spring cron has 6 fields | `FixedSchedulerService.java` | Field order: `second minute hour day month weekday` |
| Single-threaded default | `SchedulingConfig.java` | Always configure a `ThreadPoolTaskScheduler` |
| Dynamic scheduling | `DynamicSchedulerService.java` | `TaskScheduler.schedule()` returns `ScheduledFuture<?>` — cancel it anytime |
| `@Async` proxy limitation | `AsyncTaskService.java` | `this.method()` bypasses the proxy — must call through a Spring bean |
| `@Async void` exception handling | `AsyncConfig.java` | `AsyncUncaughtExceptionHandler` is your only hook for void @Async errors |
| Quartz `JobDataMap` | `QuartzConfig.java`, `ReportGenerationJob.java` | Pass parameters to jobs via `JobDataMap`; access with `context.getMergedJobDataMap()` |
| Stateful Quartz jobs | `DataCleanupJob.java` | `@PersistJobDataAfterExecution` + `@DisallowConcurrentExecution` |
| Spring autowiring in Quartz | `QuartzConfig.java` | Spring Boot's auto-configured `SpringBeanJobFactory` enables `@Autowired` inside `Job` classes |
| Cluster-safe scheduling | `DataCleanupJob.java` | `@DisallowConcurrentExecution` + JDBC store = only one node fires per trigger |
| Execution observability | `JobExecutionLog.java`, `JobAuditService.java` | Record start/end/duration in DB — query via `/api/audit` |
| Testing async code | `SchedulingIntegrationTest.java` | Use **Awaitility** — never `Thread.sleep()` in tests |
