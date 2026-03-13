package com.bootinternals.service;

import com.bootinternals.bpp.MonitoredMethodRegistry.Monitored;

/**
 * ProductService — interface-based service so TimingBeanPostProcessor
 * can wrap it with a JDK dynamic proxy.
 *
 * INTERVIEW: Spring creates a JDK dynamic proxy when the bean implements
 * at least one interface. CGLIB is used when there's no interface (or when
 * proxyTargetClass=true is forced). Spring Boot enables CGLIB by default
 * for @Transactional and AOP, but BeanPostProcessor proxies follow the
 * JDK rule when using Proxy.newProxyInstance().
 */
public interface ProductService {

    @Monitored(description = "Create a new product")
    String createProduct(String name, double price);

    @Monitored(description = "Find product by id")
    String findProduct(Long id);

    String listAll();
}
