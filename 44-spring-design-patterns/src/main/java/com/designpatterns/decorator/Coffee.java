package com.designpatterns.decorator;

import java.math.BigDecimal;

/**
 * Decorator pattern — coffee ordering with condiments.
 */
public interface Coffee {
    String getDescription();
    BigDecimal getCost();
}
