package com.corejava.collections;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * INTERVIEW TOPIC: HashMap Internals
 *
 * Key facts:
 * - Default initial capacity: 16, load factor: 0.75
 * - When size > capacity * loadFactor → resize (double capacity, rehash ALL entries)
 * - Before Java 8: collision = linked list. Java 8+: linked list → red-black tree when bucket size ≥ 8
 * - Tree is reverted to linked list when bucket size drops below 6 (after removal)
 * - hash() applies extra XOR to spread high bits: h ^ (h >>> 16)
 * - NOT thread-safe. Use ConcurrentHashMap or Collections.synchronizedMap() for concurrency.
 */
public class HashMapInternalsDemo {

    // -----------------------------------------------------------------------
    // 1. Basic HashMap behaviour
    // -----------------------------------------------------------------------
    public Map<String, String> basicHashMapBehaviour() {
        // Capacity 16, load factor 0.75 → resize at 12 entries
        Map<String, String> map = new HashMap<>();

        // put() — O(1) average, O(n) worst (hash collision)
        map.put("apple",  "fruit");
        map.put("banana", "fruit");
        map.put("carrot", "vegetable");

        // get() — O(1) average
        String category = map.get("apple");   // "fruit"

        // containsKey — O(1); containsValue — O(n) (scans every bucket)
        boolean hasApple = map.containsKey("apple");

        // null key is allowed (stored in bucket 0) — but excluded from JSON serialisation demo
        // map.put(null, "nullKeyValue");  // valid Java, not JSON-serialisable

        // putIfAbsent — atomic check+insert
        map.putIfAbsent("apple", "overrideAttempt"); // keeps "fruit"

        // compute — merge old + new value
        Map<String, Integer> wordCount = new HashMap<>();
        String[] words = {"a", "b", "a", "c", "a", "b"};
        for (String w : words) {
            wordCount.merge(w, 1, Integer::sum); // {a=3, b=2, c=1}
        }

        return map;
    }

    // -----------------------------------------------------------------------
    // 2. equals() / hashCode() CONTRACT — most important HashMap interview topic
    // -----------------------------------------------------------------------
    /**
     * RULE: If a.equals(b) → a.hashCode() == b.hashCode()
     * BREAKING the contract causes silent data loss in HashMap / HashSet.
     */
    public String equalsHashCodeContract() {
        // Person with ONLY equals() overridden — hashCode broken
        Set<PersonBad> badSet = new HashSet<>();
        badSet.add(new PersonBad("Alice", 30));
        badSet.add(new PersonBad("Alice", 30));
        // BOTH entries are in the set! Different hashCodes → different buckets
        int badSize = badSet.size(); // 2 — BUG

        // Person with CORRECT equals() + hashCode()
        Set<PersonGood> goodSet = new HashSet<>();
        goodSet.add(new PersonGood("Alice", 30));
        goodSet.add(new PersonGood("Alice", 30));
        int goodSize = goodSet.size(); // 1 — correct

        return "bad=" + badSize + ", good=" + goodSize;
    }

    // -----------------------------------------------------------------------
    // 3. LinkedHashMap — insertion-order (default) or access-order (LRU cache)
    // -----------------------------------------------------------------------
    public Map<Integer, String> lruCacheWithLinkedHashMap(int capacity) {
        // accessOrder=true → get() and put() move entry to tail (most recently used)
        // Override removeEldestEntry → auto-evict when over capacity
        return new LinkedHashMap<>(capacity, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Integer, String> eldest) {
                return size() > capacity;   // evict LRU entry when over limit
            }
        };
    }

    // -----------------------------------------------------------------------
    // 4. TreeMap — sorted by natural order or custom Comparator
    // -----------------------------------------------------------------------
    public void treeMapDemo() {
        // Sorted by key natural order (alphabetical for String)
        TreeMap<String, Integer> treeMap = new TreeMap<>();
        treeMap.put("banana", 2);
        treeMap.put("apple",  1);
        treeMap.put("cherry", 3);

        String first   = treeMap.firstKey();                    // "apple"
        String last    = treeMap.lastKey();                     // "cherry"
        String floor   = treeMap.floorKey("blueberry");        // "banana" (<=)
        String ceiling = treeMap.ceilingKey("blueberry");      // "cherry" (>=)

        // NavigableMap range view — keys from "apple" (inclusive) to "cherry" (exclusive)
        NavigableMap<String, Integer> sub = treeMap.subMap("apple", true, "cherry", false);

        // Reverse order view
        NavigableMap<String, Integer> desc = treeMap.descendingMap();
    }

    // -----------------------------------------------------------------------
    // 5. ConcurrentHashMap — Java 8+ internals
    // -----------------------------------------------------------------------
    public void concurrentHashMapDemo() {
        ConcurrentHashMap<String, Integer> chm = new ConcurrentHashMap<>();

        // Java 8+: fine-grained locking — only synchronises on individual bins (not segments)
        // Uses CAS (Compare-And-Swap) for empty bins → no lock needed
        // Uses synchronized on bin head for non-empty bins (replaces Java 7 segment locking)

        chm.put("key1", 1);

        // compute() — atomic read-modify-write
        chm.compute("key1", (k, v) -> v == null ? 1 : v + 1);

        // computeIfAbsent — thread-safe lazy initialisation
        chm.computeIfAbsent("key2", k -> expensiveCompute(k));

        // merge — combine existing and new value atomically
        chm.merge("counter", 1, Integer::sum);

        // Does NOT allow null keys or null values (unlike HashMap)
        // Reason: null ambiguity — is get(key)==null "not present" or "value is null"?

        // Bulk operations — forEach, reduce, search (run in parallel)
        chm.forEachValue(1, System.out::println);
        long sum = chm.reduceValuesToLong(1, Long::valueOf, 0L, Long::sum);
    }

    // -----------------------------------------------------------------------
    // 6. PriorityQueue — min-heap internals
    // -----------------------------------------------------------------------
    public void priorityQueueDemo() {
        // Default: min-heap (natural ordering)
        PriorityQueue<Integer> minHeap = new PriorityQueue<>();
        minHeap.offer(5);  // O(log n)
        minHeap.offer(1);
        minHeap.offer(3);

        int min = minHeap.peek();  // 1 — O(1), doesn't remove
        int removed = minHeap.poll(); // 1 — O(log n)

        // Max-heap using reversed comparator
        PriorityQueue<Integer> maxHeap = new PriorityQueue<>(Comparator.reverseOrder());
        maxHeap.offer(5);
        maxHeap.offer(1);
        maxHeap.offer(3);
        int max = maxHeap.peek(); // 5

        // Custom comparator — sort tasks by priority number (lower = higher priority)
        record Task(String name, int priority) {}
        PriorityQueue<Task> taskQueue = new PriorityQueue<>(
                Comparator.comparingInt(Task::priority));
        taskQueue.offer(new Task("Low priority job", 10));
        taskQueue.offer(new Task("Critical job",      1));
        taskQueue.offer(new Task("Medium job",         5));
        Task next = taskQueue.poll(); // "Critical job" (priority=1)

        // Heap property: parent ≤ children (min-heap)
        // Internally stored in an array: children of index i are at 2i+1 and 2i+2
    }

    // -----------------------------------------------------------------------
    // 7. ArrayDeque vs LinkedList
    // -----------------------------------------------------------------------
    public void dequeDemo() {
        // ArrayDeque — backed by resizable array, no null elements
        // LinkedList — doubly-linked, allows null
        // PREFER ArrayDeque: less memory (no node objects), better cache locality

        Deque<String> deque = new ArrayDeque<>();
        deque.addFirst("B");
        deque.addFirst("A"); // stack: A, B
        deque.addLast("C");  // queue: A, B, C

        String peek = deque.peekFirst(); // "A" — no remove
        String poll = deque.pollFirst(); // "A" — removes

        // Use as stack (LIFO)
        Deque<String> stack = new ArrayDeque<>();
        stack.push("first");
        stack.push("second");
        String top = stack.pop(); // "second"

        // Use as queue (FIFO)
        Queue<String> queue = new ArrayDeque<>();
        queue.offer("first");
        queue.offer("second");
        String head = queue.poll(); // "first"
    }

    // helper
    private Integer expensiveCompute(String key) {
        return key.length();
    }

    // -----------------------------------------------------------------------
    // Bad/Good equals+hashCode examples
    // -----------------------------------------------------------------------
    static class PersonBad {
        String name; int age;
        PersonBad(String name, int age) { this.name = name; this.age = age; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof PersonBad p)) return false;
            return age == p.age && Objects.equals(name, p.name);
        }
        // hashCode() NOT overridden → uses Object's identity-based hashCode → BROKEN
    }

    static class PersonGood {
        String name; int age;
        PersonGood(String name, int age) { this.name = name; this.age = age; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof PersonGood p)) return false;
            return age == p.age && Objects.equals(name, p.name);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, age); // consistent with equals
        }
    }
}
