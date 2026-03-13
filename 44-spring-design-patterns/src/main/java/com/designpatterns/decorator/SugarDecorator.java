package com.designpatterns.decorator;

import java.math.BigDecimal;

public class SugarDecorator extends CoffeeDecorator {
    public SugarDecorator(Coffee coffee) { super(coffee); }
    @Override public String getDescription() { return coffee.getDescription() + ", Sugar"; }
    @Override public BigDecimal getCost()     { return coffee.getCost().add(new BigDecimal("0.10")); }
}
