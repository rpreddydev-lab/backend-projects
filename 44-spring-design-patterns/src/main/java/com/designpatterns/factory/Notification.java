package com.designpatterns.factory;

/**
 * Factory Method pattern — abstract product.
 */
public interface Notification {
    String send(String recipient, String message);
    String getType();
}
