package com.designpatterns.proxy;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Real subject — actual business logic */
@Service @Slf4j
public class UserServiceImpl implements UserService {

    private final Map<Long, String> store = new ConcurrentHashMap<>();
    private long idSeq = 1;

    @Override
    public String getUser(Long id) {
        log.info("UserService.getUser({})", id);
        return store.getOrDefault(id, "NOT_FOUND");
    }

    @Override
    public String createUser(String name, String email) {
        long id = idSeq++;
        store.put(id, name + "<" + email + ">");
        log.info("UserService.createUser {} -> id {}", name, id);
        return "User created with id=" + id;
    }

    @Override
    public void deleteUser(Long id) {
        store.remove(id);
        log.info("UserService.deleteUser({})", id);
    }
}
