package com.designpatterns.decorator;

import java.math.BigDecimal;

/** Abstract decorator — wraps a Coffee */
public abstract class CoffeeDecorator implements Coffee {
    protected final Coffee coffee;
    protected CoffeeDecorator(Coffee coffee) { this.coffee = coffee; }
    @Override public String getDescription() { return coffee.getDescription(); }
    @Override public BigDecimal getCost()     { return coffee.getCost(); }
}
