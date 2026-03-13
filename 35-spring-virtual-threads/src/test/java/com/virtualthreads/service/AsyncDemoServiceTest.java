package com.virtualthreads.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class AsyncDemoServiceTest {

    @Autowired AsyncDemoService asyncDemoService;

    @Test
    void asyncTask_returnsCompletedFuture() throws Exception {
        CompletableFuture<String> future = asyncDemoService.asyncTask("hello", 10);
        String result = future.get();
        assertThat(result).contains("hello").contains("virtual=");
    }

    @Test
    void parallelFetch_returnsResultsForAllItems() throws Exception {
        List<String> items = List.of("item-1", "item-2", "item-3");
        CompletableFuture<List<String>> future = asyncDemoService.parallelFetch(items, 10);
        List<String> results = future.get();
        assertThat(results).hasSize(3);
        assertThat(results).allMatch(r -> r.contains("virtual="));
    }

    @Test
    void threadInfo_returnsVirtualThreadInfo() throws Exception {
        CompletableFuture<AsyncDemoService.ThreadInfo> future = asyncDemoService.threadInfo();
        AsyncDemoService.ThreadInfo info = future.get();
        assertThat(info).isNotNull();
        assertThat(info.name()).isNotBlank();
        // @Async runs on virtual thread executor — should be virtual
        assertThat(info.virtual()).isTrue();
    }
}
