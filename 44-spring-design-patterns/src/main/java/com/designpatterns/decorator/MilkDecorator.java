package com.designpatterns.decorator;

import java.math.BigDecimal;

public class MilkDecorator extends CoffeeDecorator {
    public MilkDecorator(Coffee coffee) { super(coffee); }
    @Override public String getDescription() { return coffee.getDescription() + ", Milk"; }
    @Override public BigDecimal getCost()     { return coffee.getCost().add(new BigDecimal("0.25")); }
}
