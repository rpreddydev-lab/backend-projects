package com.designpatterns.decorator;

import java.math.BigDecimal;

public class VanillaDecorator extends CoffeeDecorator {
    public VanillaDecorator(Coffee coffee) { super(coffee); }
    @Override public String getDescription() { return coffee.getDescription() + ", Vanilla"; }
    @Override public BigDecimal getCost()     { return coffee.getCost().add(new BigDecimal("0.50")); }
}
