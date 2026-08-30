package demo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Knobs for pushing this JVM into the states pop looks for.
 *
 * <p>Each endpoint corresponds to one of the investigator's checks, so a finding can be produced
 * on demand and then seen firing. Nothing here is clever — the point is to be obviously,
 * measurably unhealthy in a way that shows up in actuator metrics.
 */
@RestController
public class LoadController {

    /** Static so the leaked arrays are never collectable — that is the whole idea. */
    private static final List<byte[]> LEAKED = new ArrayList<>();
    private static final Object LOCK = new Object();
    private static final AtomicInteger PARKED = new AtomicInteger();

    @GetMapping("/api/orders")
    public Map<String, Object> orders() {
        return Map.of("orders", List.of(
                Map.of("id", 1, "status", "PAID"),
                Map.of("id", 2, "status", "SHIPPED")));
    }

    /** Grows the heap by {@code mb} megabytes and never lets go. */
    @GetMapping("/load/leak")
    public Map<String, Object> leak(@RequestParam(defaultValue = "64") int mb) {
        for (int i = 0; i < mb; i++) {
            LEAKED.add(new byte[1024 * 1024]);
        }
        Runtime runtime = Runtime.getRuntime();
        long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
        return Map.of("leakedMb", LEAKED.size(), "heapUsedMb", usedMb);
    }

    /** Frees it again, so the demo can be reset without a restart. */
    @GetMapping("/load/release")
    public Map<String, Object> release() {
        int freed = LEAKED.size();
        LEAKED.clear();
        System.gc();
        return Map.of("freedMb", freed);
    }

    /** Parks {@code n} threads on a shared monitor, so they show up as BLOCKED. */
    @GetMapping("/load/block")
    public Map<String, Object> block(@RequestParam(defaultValue = "12") int n,
                                     @RequestParam(defaultValue = "60") int seconds) {
        // One holder keeps the monitor for the duration; everyone else piles up behind it.
        Thread holder = Thread.ofPlatform().name("lock-holder").start(() -> {
            synchronized (LOCK) {
                sleep(seconds * 1000L);
            }
        });
        sleep(100);
        for (int i = 0; i < n; i++) {
            Thread.ofPlatform().name("blocked-" + i).start(() -> {
                PARKED.incrementAndGet();
                synchronized (LOCK) {
                    PARKED.decrementAndGet();
                }
            });
        }
        return Map.of("holder", holder.getName(), "contending", n, "forSeconds", seconds);
    }

    /** Spawns {@code n} sleeping threads, to drive the live-thread count up. */
    @GetMapping("/load/threads")
    public Map<String, Object> threads(@RequestParam(defaultValue = "600") int n,
                                       @RequestParam(defaultValue = "120") int seconds) {
        for (int i = 0; i < n; i++) {
            Thread.ofPlatform().daemon().name("filler-" + i).start(() -> sleep(seconds * 1000L));
        }
        return Map.of("spawned", n, "liveThreads", Thread.activeCount());
    }

    /** A slow endpoint, to raise the mean of http.server.requests. */
    @GetMapping("/load/slow")
    public Map<String, Object> slow(@RequestParam(defaultValue = "1500") int ms) {
        sleep(ms);
        return Map.of("sleptMs", ms);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
