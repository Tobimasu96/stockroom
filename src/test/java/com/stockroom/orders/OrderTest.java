package com.stockroom.orders;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertThrows;
import com.stockroom.products.Product;
import java.math.BigDecimal;
import java.util.List;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class OrderTest {

    private Order createValidOrder() {
        Product book = new Product("BOOK-Red", "Red Book", new BigDecimal("4.50"), 3);
        OrderLine line = new OrderLine(book, new BigDecimal("4.50"), 5);
        List<OrderLine> lines = new ArrayList<>();
        lines.add(line);
       return new Order(lines);

    }

    @Test
    void newOrderIsPlaced () {
       Order order = createValidOrder();
        assertEquals(OrderStatus.PLACED, order.getStatus());
    }

    @Test
    void placedOrderCanBeFulfilled () {
        Order order = createValidOrder();
        order.fulfill();
        assertEquals(OrderStatus.FULFILLED, order.getStatus());
    }

    @Test
    void placedOrderCanBeCancelled () {
        Order order = createValidOrder();
        order.cancel();
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
    }

    @Test
    void fulfilledOrderCannotBeCancelled () {
        Order order = createValidOrder();
        order.fulfill();
        assertThrows(IllegalStateException.class, () -> order.cancel());
        assertEquals(OrderStatus.FULFILLED, order.getStatus());
    }

    @Test
    void cancelledOrderCannotBeFulfilled () {
        Order order = createValidOrder();
        order.cancel();
        assertThrows(IllegalStateException.class, () -> order.fulfill());
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
    }

    @Test
    void cancelledOrderCannotBeCancelledAgain () {
        Order order = createValidOrder();
        order.cancel();
        assertThrows(IllegalStateException.class, () -> order.cancel());
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
    }

    @Test
    void fulfilledOrderCannotBeFulfilledAgain () {
        Order order = createValidOrder();
        order.fulfill();
        assertThrows(IllegalStateException.class, () -> order.fulfill());
        assertEquals(OrderStatus.FULFILLED, order.getStatus());
    }

    @Test
    void rejectsNullLines () {
        assertThrows(IllegalArgumentException.class, () -> new Order (null));
    }

    @Test
    void rejectsEmptyLines () {
        List<OrderLine> lines = new ArrayList<>();
        assertThrows(IllegalArgumentException.class, () -> new Order(lines));
    }

    @Test
    void rejectsNullLineElements () {
        List<OrderLine> lines = new ArrayList<>();
        lines.add(null);
        assertThrows(IllegalArgumentException.class, () -> new Order(lines));

    }


    @Test
    void clearingOriginalListDoesNotChangeOrder () {
        Product book = new Product ("RED-BOOK", "Red Book", new BigDecimal("4.50"), 3);
        OrderLine line = new OrderLine (book, new BigDecimal("4.50"), 3);
        List<OrderLine> lines = new ArrayList<>();
        lines.add(line);
        Order order = new Order (lines);
        lines.clear();
        assertEquals(1,order.getLines().size());
        assertEquals(line, order.getLines().get(0));
    }

    @Test
    void clearingReturnedListDoesNotChangeOrder () {
        Order order = createValidOrder();
        List<OrderLine> returnedLines = order.getLines();
        returnedLines.clear();
        assertEquals(1, order.getLines().size());
    }

    @Test
    void storesTwoDifferentProductLines () {
        Product book = new Product ("RED-BOOK", "Red Book", new BigDecimal("4.50"), 3);
        Product pen =  new Product ("PEN-001", "Blue Pen", new BigDecimal("3.50"), 3);
        OrderLine bookLine = new OrderLine(book, new BigDecimal("4.50"), 5);
        OrderLine penLine = new OrderLine(pen, new BigDecimal("3.50"), 2);
        List<OrderLine> lines = List.of(bookLine, penLine);
        Order order = new Order(lines);
        assertEquals(bookLine, order.getLines().get(0));
        assertEquals(penLine, order.getLines().get(1));
        assertEquals(2, order.getLines().size());

    }


    @Test
    void calculatesTotalUsingSnapshotPrices () {
        Product book = new Product ("RED-BOOK", "Red Book", new BigDecimal("4.50"), 3);
        Product pen = new Product ("PEN-001", "Blue Pen", new BigDecimal("3.50"), 3);
        OrderLine bookLine = new OrderLine(book, new BigDecimal("4.00"), 5);
        OrderLine penLine = new OrderLine(pen, new BigDecimal("3.00"), 2);
        List<OrderLine> lines = new ArrayList<>();
        lines.add(bookLine);
        lines.add(penLine);
        Order order = new Order(lines);
        assertEquals(new BigDecimal("26.00"), order.calculateTotal());

    }
}
