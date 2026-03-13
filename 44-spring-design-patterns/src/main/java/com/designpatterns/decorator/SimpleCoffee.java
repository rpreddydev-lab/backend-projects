package com.designpatterns.decorator;

import java.math.BigDecimal;

public class SimpleCoffee implements Coffee {
    @Override public String getDescription() { return "Simple Coffee"; }
    @Override public BigDecimal getCost()     { return new BigDecimal("1.00"); }
}
