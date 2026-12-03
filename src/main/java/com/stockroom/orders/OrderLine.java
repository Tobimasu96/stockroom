package com.stockroom.orders;
import java.math.BigDecimal;
import java.math.RoundingMode;
import com.stockroom.products.Product;

public class OrderLine {

    private BigDecimal unitPriceSnapshot;
    private int quantity;
    private Product product;

    public Product getProduct () {
        return this.product;
    }

    public BigDecimal getUnitPriceSnapshot () {
        return this.unitPriceSnapshot;
    }

    public int getQuantity () {
        return this.quantity;
    }

    public BigDecimal calculatedTotal () {
        return unitPriceSnapshot.multiply(BigDecimal.valueOf(quantity));
    }


    public OrderLine (Product product, BigDecimal unitPriceSnapshot, int quantity) {
        if(product == null) {
            throw new IllegalArgumentException("Product cannot be null");
        }
        this.product = product;

        if(unitPriceSnapshot == null) {
           throw new IllegalArgumentException("Unit price snapshot cannot be null!");
        }

        if(unitPriceSnapshot.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Unit price snapshot cannot be negative");
        }

        if(quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        this.quantity = quantity;

        try {
            this.unitPriceSnapshot = unitPriceSnapshot.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException error) {
            throw new IllegalArgumentException("Unit price snapshot must be an exact number of pennies");
        }
    }

}
