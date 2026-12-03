package com.stockroom.products;
import java.math.BigDecimal;
import java.math.RoundingMode;

public class Product {
    private String sku;
    private String name;
    private BigDecimal price;
    private boolean active = true;
    private int lowStockThreshold;

    public String getSku() {
        return this.sku;
    }
    public String getName() {
        return this.name;
    }
    public BigDecimal getPrice() {
        return this.price;
    }

    public boolean isActive() {
            return this.active;
    }

    public void archive() {
        this.active = false;
    }

    public int getLowStockThreshold() {
        return this.lowStockThreshold;
    }


    public Product(String sku, String name, BigDecimal price, int lowStockThreshold) {
        this.sku = sku;
        this.name = name;
        this.lowStockThreshold = lowStockThreshold;

        if (sku == null || sku.isBlank()) {
             throw new IllegalArgumentException("Sku cannot be blank!");
        }

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name cannot be blank!");
        }

        if (price == null) {
            throw new IllegalArgumentException("The price cannot be null!");
        }

        if (price.compareTo(BigDecimal.ZERO) < 0) {
             throw new IllegalArgumentException("Price is negative!");
        }


        try {
            this.price = price.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException error) {
            throw new IllegalArgumentException("Price must be an exact number of pennies.");
        }

        if (lowStockThreshold < 0 ){
            throw new IllegalArgumentException("Low-stock threshold cannot be negative");
        }
    }


}
