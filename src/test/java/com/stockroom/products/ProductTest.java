package com.stockroom.products;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class ProductTest {
    @Test
    void rejectsNullSku() {
        assertThrows(IllegalArgumentException.class, () -> new Product(null, "Blue Pen", new BigDecimal("4.50"), 5));
    }

    @Test
    void rejectsEmptySku() {
        assertThrows(IllegalArgumentException.class, () -> new Product("", "Blue Pen", new BigDecimal("4.50"), 5));
    }

    @Test
    void rejectsBlankSku() {
        assertThrows(IllegalArgumentException.class, () -> new Product(" ", "Blue Pen", new BigDecimal("4.50"), 5));
    }

    @Test
    void rejectsNullName() {
        assertThrows(IllegalArgumentException.class, () -> new Product("PEN-001", null, new BigDecimal("4.50"), 5));
    }

    @Test
    void rejectsBlankName() {
        assertThrows(IllegalArgumentException.class, () -> new Product("PEN-001", " ", new BigDecimal("4.50"), 5));
    }

    @Test
    void rejectsEmptyName() {
        assertThrows(IllegalArgumentException.class, () -> new Product("PEN-001", "", new BigDecimal("4.50"), 5));
    }

    @Test
    void rejectsNullPrice() {
        assertThrows(IllegalArgumentException.class, () -> new Product("PEN-001", "Blue Pen", null, 5));
    }

    @Test
    void rejectsNegativePrice() {
        assertThrows(IllegalArgumentException.class, () -> new Product("PEN-001", "Blue Pen", new BigDecimal("-0.01"), 5));
    }

    @Test
    void storesValidSkuAndNameAndPrice() {
        Product product = new Product("PEN-001", "Blue Pen", new BigDecimal("4.50"),5);
        assertEquals("PEN-001", product.getSku());
        assertEquals("Blue Pen", product.getName());
        assertEquals(new BigDecimal("4.50"), product.getPrice());
        assertEquals(5 , product.getLowStockThreshold());
    }

    @Test
    void acceptsZeroPrice() {
        Product product = new Product("PEN-001", "Blue Pen", BigDecimal.ZERO,5);
        assertEquals(new BigDecimal("0.00"), product.getPrice());
    }

    @Test
    void normalizesOneDecimalPrice() {
        Product product = new Product("PEN-001", "Blue Pen", new BigDecimal("4.5"), 5);
        assertEquals(new BigDecimal("4.50"), product.getPrice());
    }

    @Test
    void normalizesTrailingZeroPrice() {
        Product product = new Product("PEN-001", "Blue Pen", new BigDecimal("4.500"), 5);
        assertEquals(new BigDecimal("4.50"), product.getPrice());
    }

    @Test
    void rejectsFractionalPennyPrice() {
        assertThrows(IllegalArgumentException.class, () -> new Product("PEN-001", "Blue Pen", new BigDecimal("4.501"), 5));
    }

    @Test
    void newProductIsActive() {
        Product product = new Product("PEN-001", "Blue Pen", new BigDecimal("4.50"), 5);
        assertEquals(true, product.isActive());
    }

    @Test
    void archiveMakesProductInactive() {
        Product product = new Product("PEN-001", "Blue Pen", new BigDecimal("4.50"),5);
        product.archive();
        assertEquals(false, product.isActive());
    }

    @Test
    void archivingTwiceLeavesProductInactive() {
        Product product = new Product("PEN-001", "Blue Pen", new BigDecimal("4.50"), 5);
        product.archive();
        product.archive();
        assertEquals(false, product.isActive());
    }

    @Test
    void archivePreservesProductDetails() {
        Product product = new Product("PEN-001", "Blue Pen", new BigDecimal("4.50"),5);
        product.archive();
        assertEquals("PEN-001", product.getSku());
        assertEquals("Blue Pen", product.getName());
        assertEquals( new BigDecimal("4.50"), product.getPrice());
        assertEquals(5, product.getLowStockThreshold());
    }

    @Test
    void  acceptsZeroLowStockThreshold() {
        Product product = new Product("PEN-001", "Blue Pen", new BigDecimal("4.50"), 0);
        assertEquals(0, product.getLowStockThreshold());
    }

    @Test
    void rejectsNegativeLowStockThreshold() {
        assertThrows(IllegalArgumentException.class,() -> new Product("PEN-001", "Blue Pen", new BigDecimal("4.50"), -1));
    }


}