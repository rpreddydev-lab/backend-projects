package com.bootinternals.service;

import com.bootinternals.bpp.MonitoredMethodRegistry.Monitored;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
public class ProductServiceImpl implements ProductService {

    private final Map<Long, String> store = new ConcurrentHashMap<>();
    private final AtomicLong idSeq = new AtomicLong(1);

    @Override
    @Monitored(description = "Create a new product")
    public String createProduct(String name, double price) {
        long id = idSeq.getAndIncrement();
        String product = "Product{id=%d, name='%s', price=%.2f}".formatted(id, name, price);
        store.put(id, product);
        log.info("[ProductService] created: {}", product);
        return product;
    }

    @Override
    @Monitored(description = "Find product by id")
    public String findProduct(Long id) {
        return store.getOrDefault(id, "NOT_FOUND");
    }

    @Override
    public String listAll() {
        return store.values().toString();
    }
}
