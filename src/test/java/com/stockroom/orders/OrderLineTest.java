package com.stockroom.orders;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import com.stockroom.products.Product;

public class OrderLineTest {

    Product book = new Product("BOOK-RED", "Red Book", new BigDecimal("4.50"),5);

    @Test
    void storesUnitPriceSnapshot () {
        OrderLine orderLine = new OrderLine(book, new BigDecimal("4.50"), 3);
        assertEquals(new BigDecimal("4.50"),orderLine.getUnitPriceSnapshot());
        assertEquals(3, orderLine.getQuantity());
    }

    @Test
    void calculateLineTotal () {
        OrderLine orderLine = new OrderLine(book, new BigDecimal("4.50"), 3);
        assertEquals(new BigDecimal("13.50"), orderLine.calculatedTotal());
    }

    @Test
    void rejectsNullUnitPriceSnapshot () {
        assertThrows(IllegalArgumentException.class, () -> new OrderLine(book, null, 3));
    }

    @Test
    void rejectsNegativePriceSnapshot () {
        assertThrows(IllegalArgumentException.class, () -> new OrderLine(book, new BigDecimal("-0.01"), 3));
    }

    @Test
    void acceptsZeroUnitPriceSnapshot () {
        OrderLine orderLine = new OrderLine(book, BigDecimal.ZERO, 3);
        assertEquals(new BigDecimal("0.00"), orderLine.getUnitPriceSnapshot());
        assertEquals(new BigDecimal("0.00"), orderLine.calculatedTotal());

    }

    @Test
    void normalizesOneDecimalUnitPriceSnapshot () {
        OrderLine orderLine = new OrderLine(book, new BigDecimal("4.5"), 3);
        assertEquals(new BigDecimal("4.50"), orderLine.getUnitPriceSnapshot());
    }

    @Test
    void normalizesTrailingZeroUnitPriceSnapshot () {
        OrderLine orderLine = new OrderLine(book, new BigDecimal("4.500"), 3);
        assertEquals(new BigDecimal("4.50"), orderLine.getUnitPriceSnapshot());
    }

    @Test
    void rejectsFractionalPennyUnitPriceSnapshot () {
        assertThrows(IllegalArgumentException.class, () -> new OrderLine(book, new BigDecimal("4.501"),3 ));
    }


    @Test
    void rejectZeroQuantity () {
        assertThrows(IllegalArgumentException.class, () -> new OrderLine(book, new BigDecimal("4.50"), 0));
    }

    @Test
    void rejectNegativeQuantity () {
        assertThrows(IllegalArgumentException.class, () -> new OrderLine(book, new BigDecimal("4.50"), -1));
    }

    @Test
    void smallestAcceptedQuantity () {
        OrderLine orderLine = new OrderLine(book, new BigDecimal("4.50"), 1);
        assertEquals(new BigDecimal("4.50"), orderLine.calculatedTotal());
        assertEquals(1, orderLine.getQuantity());
    }

    @Test
    void rejectsNullProduct () {
        assertThrows(IllegalArgumentException.class, () -> new OrderLine(null, new BigDecimal("4.50"), 3));
    }

    @Test
    void storesProduct() {
        OrderLine orderLine = new OrderLine(book, new BigDecimal("4.50"), 3);
        assertEquals(book, orderLine.getProduct());
    }
}
