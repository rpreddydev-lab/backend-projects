package com.corejava.exceptions;

import java.io.*;

/**
 * INTERVIEW TOPIC: Exception Handling Best Practices
 *
 * Covers: checked vs unchecked, try-with-resources, chaining, custom exceptions,
 *         multi-catch, finally edge cases.
 */
public class ExceptionHandlingDemo {

    // =======================================================================
    // 1. Checked vs Unchecked Exceptions
    // =======================================================================
    /**
     * CHECKED exceptions:
     * - Extend Exception (but not RuntimeException)
     * - Must be declared with throws OR caught — compiler enforces this
     * - Use for RECOVERABLE errors the caller should handle: IOException, SQLException
     *
     * UNCHECKED exceptions:
     * - Extend RuntimeException (or Error)
     * - Compiler does NOT force you to handle them
     * - Use for PROGRAMMING ERRORS or situations caller can't reasonably recover from
     *   Examples: NullPointerException, IllegalArgumentException, IllegalStateException
     *
     * Modern practice (Spring, Hibernate): prefer unchecked exceptions.
     * Checked exceptions create tight coupling and verbose code.
     */

    // Checked — caller MUST handle
    public String readFile(String path) throws IOException {
        return new String(new FileInputStream(path).readAllBytes()); // throws IOException
    }

    // Unchecked — caller doesn't have to catch
    public void validateAge(int age) {
        if (age < 0 || age > 150)
            throw new IllegalArgumentException("Invalid age: " + age);
    }

    // =======================================================================
    // 2. Custom Exceptions
    // =======================================================================

    // Application-specific unchecked exception — the preferred modern pattern
    public static class UserNotFoundException extends RuntimeException {
        private final Long userId;

        public UserNotFoundException(Long userId) {
            super("User not found with id: " + userId);
            this.userId = userId;
        }

        public UserNotFoundException(Long userId, Throwable cause) {
            super("User not found with id: " + userId, cause); // exception chaining
            this.userId = userId;
        }

        public Long getUserId() { return userId; }
    }

    public static class OrderProcessingException extends RuntimeException {
        private final String orderId;
        private final String reason;

        public OrderProcessingException(String orderId, String reason) {
            super("Failed to process order " + orderId + ": " + reason);
            this.orderId = orderId;
            this.reason  = reason;
        }

        public OrderProcessingException(String orderId, String reason, Throwable cause) {
            super("Failed to process order " + orderId + ": " + reason, cause);
            this.orderId = orderId;
            this.reason  = reason;
        }

        public String getOrderId() { return orderId; }
        public String getReason()  { return reason; }
    }

    // =======================================================================
    // 3. Exception Chaining — preserves root cause
    // =======================================================================
    public void exceptionChainingDemo() {
        try {
            callLowLevelCode();
        } catch (IOException e) {
            // Wrap low-level checked exception in domain exception (chain the cause)
            throw new OrderProcessingException("ORD-001", "I/O failure", e);
            // Calling code sees domain exception; root cause preserved via getCause()
        }
    }

    private void callLowLevelCode() throws IOException {
        throw new IOException("Disk read failed");
    }

    // BAD: swallowing the cause — root cause lost forever
    public void swallowCause() {
        try {
            callLowLevelCode();
        } catch (IOException e) {
            throw new RuntimeException("Something went wrong"); // cause discarded!
        }
    }

    // =======================================================================
    // 4. try-with-resources — AutoCloseable
    // =======================================================================
    public String readFileCorrectly(String path) throws IOException {
        // Resources opened in try(...) are AUTOMATICALLY closed in reverse order
        // Equivalent to finally { resource.close(); } but handles suppressed exceptions too
        try (FileInputStream fis = new FileInputStream(path);
             BufferedReader reader = new BufferedReader(new InputStreamReader(fis))) {
            return reader.readLine();
        }
        // reader closed first, then fis — reverse order of declaration
    }

    // Suppressed exceptions — what happens when BOTH body and close() throw
    public void suppressedExceptionsDemo() {
        try (AutoCloseableResource resource = new AutoCloseableResource()) {
            resource.doWork();   // throws WorkException
            // close() ALSO throws CloseException
            // Java appends CloseException as SUPPRESSED to WorkException
        } catch (Exception e) {
            System.out.println("Primary: " + e.getMessage());
            for (Throwable suppressed : e.getSuppressed()) {
                System.out.println("Suppressed: " + suppressed.getMessage());
            }
        }
    }

    static class AutoCloseableResource implements AutoCloseable {
        public void doWork() { throw new RuntimeException("WorkException"); }
        @Override public void close() { throw new RuntimeException("CloseException"); }
    }

    // =======================================================================
    // 5. Multi-catch (Java 7+)
    // =======================================================================
    public void multiCatch(String path) {
        try {
            int[] arr = new int[5];
            arr[10] = 1;       // ArrayIndexOutOfBoundsException
            readFile(path);    // IOException
        } catch (ArrayIndexOutOfBoundsException | IOException e) {
            // Handle multiple unrelated exception types in one block
            System.out.println("Error: " + e.getMessage());
            // Note: e is effectively final in multi-catch — cannot reassign
        }
    }

    // =======================================================================
    // 6. finally edge cases
    // =======================================================================
    public int finallyDemo() {
        try {
            return 1;
        } finally {
            // finally ALWAYS runs, even after return
            System.out.println("finally ran");
            // return 2; // If you return from finally, it OVERRIDES the try return!
        }
        // Result: returns 1 (finally ran but didn't override)
    }

    public int finallyWithReturn() {
        try {
            return 1;
        } finally {
            return 2; // BAD PRACTICE — overrides try's return value → returns 2
        }
    }

    // finally does NOT run when:
    // 1. System.exit() is called
    // 2. JVM crashes (OutOfMemoryError, StackOverflowError can sometimes skip it)
    // 3. Infinite loop or deadlock before finally is reached

    // =======================================================================
    // 7. Common Interview Pitfalls
    // =======================================================================
    public void catchingThrowable() {
        // BAD: catching Throwable catches Error (OutOfMemoryError, StackOverflowError)
        // These are JVM-level failures — don't try to recover from them
        try { /* ... */ }
        catch (Throwable t) { /* AVOID — too broad */ }

        // BAD: empty catch block — silently swallows exceptions
        try { /* ... */ }
        catch (Exception e) { /* NEVER DO THIS — at minimum log it */ }

        // GOOD: catch specific exception, log, re-throw or handle
        try { /* ... */ }
        catch (IllegalArgumentException e) {
            System.err.println("Validation error: " + e.getMessage());
            throw e;
        }
    }

    public void exceptionInStaticInitializer() {
        // If static initializer throws, class is NOT loaded
        // ExceptionInInitializerError wraps the original exception
        // Subsequent access to the class → NoClassDefFoundError
    }

    // NullPointerException improvement (Java 14+)
    // "Cannot invoke method 'String.length()' because 'user.address.city' is null"
    // Tells you EXACTLY which part of the chain was null
}
