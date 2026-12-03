package com.stockroom.orders;
import java.util.List;
import java.util.ArrayList;
import java.math.BigDecimal;


public class Order {

    private List<OrderLine> lines;
    private OrderStatus status = OrderStatus.PLACED;

    public Order (List<OrderLine> lines) {
        if (lines == null) {
            throw new IllegalArgumentException("Order lines cannot be null.");
        }
        this.lines = new ArrayList<>(lines);

        if (this.lines.isEmpty()) {
            throw new IllegalArgumentException("Order Lines cannot be empty.");
        }
        if (this.lines.contains(null)) {
            throw new IllegalArgumentException("Order lines cannot contain null");
        }


    }

    public OrderStatus getStatus () {
        return this.status;
    }

    public void fulfill () {
        if(this.status != OrderStatus.PLACED) {
            throw new IllegalStateException("Only placed orders can be fulfilled.");
        }
        this.status = OrderStatus.FULFILLED;
    }

    public void cancel () {
        if(this.status != OrderStatus.PLACED) {
            throw new IllegalStateException("Only placed orders can be cancelled.");
        }
        this.status = OrderStatus.CANCELLED;
    }

    public List<OrderLine> getLines () {
        return  new ArrayList<>(this.lines);
    }

    public BigDecimal calculateTotal () {
        BigDecimal total = BigDecimal.ZERO;
        for (OrderLine line : lines) {
            total = total.add(line.calculatedTotal());
        }
        return total;
    }



}
