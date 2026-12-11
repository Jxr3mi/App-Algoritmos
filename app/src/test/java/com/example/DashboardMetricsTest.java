package com.example;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.data.model.DashboardMetrics;
import com.example.data.model.Order;
import com.example.data.model.OrderChannel;
import com.example.data.model.OrderItem;
import com.example.data.model.OrderStatus;
import com.example.data.model.Product;
import com.example.data.repository.OpsRepository.OrderLineRequest;
import com.example.domain.AppMenuOption;
import com.example.domain.DashboardCalculator;
import com.example.domain.InventoryLogic;
import com.example.domain.InventoryLogic.ParsedProductInput;
import com.example.domain.InventoryStockFilter;
import com.example.domain.OrderSummaryCalculator;
import com.example.domain.OrderSummaryCalculator.OrderPreviewTotals;
import com.example.domain.OrdersLogic;
import com.example.domain.StarterGroceryCatalog;
import com.example.domain.StarterGroceryCatalog.GrocerySeedItem;
import com.google.firebase.Timestamp;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class DashboardMetricsTest {

    @Test
    public void computeCalculatesDayAndMonthTotalsExcludingCancelledOrders() {
        Calendar nowCal = Calendar.getInstance();
        nowCal.set(Calendar.YEAR, 2026);
        nowCal.set(Calendar.MONTH, Calendar.DECEMBER);
        nowCal.set(Calendar.DAY_OF_MONTH, 10);
        nowCal.set(Calendar.HOUR_OF_DAY, 14);
        nowCal.set(Calendar.MINUTE, 0);
        nowCal.set(Calendar.SECOND, 0);
        nowCal.set(Calendar.MILLISECOND, 0);
        Timestamp todayTs = new Timestamp(new Date(nowCal.getTimeInMillis()));

        Calendar earlierMonthCal = Calendar.getInstance();
        earlierMonthCal.setTimeInMillis(nowCal.getTimeInMillis());
        earlierMonthCal.set(Calendar.DAY_OF_MONTH, 3);
        Timestamp earlierMonthTs = new Timestamp(new Date(earlierMonthCal.getTimeInMillis()));

        Calendar lastMonthCal = Calendar.getInstance();
        lastMonthCal.setTimeInMillis(nowCal.getTimeInMillis());
        lastMonthCal.add(Calendar.MONTH, -1);
        Timestamp lastMonthTs = new Timestamp(new Date(lastMonthCal.getTimeInMillis()));

        List<Product> products = Arrays.asList(
                new Product("p1", "ws1", Collections.emptyList(), "A", "", "Cat", 10.0, 25.0, 2L, 5L),
                new Product("p2", "ws1", Collections.emptyList(), "B", "", "Cat", 5.0, 15.0, 0L, 3L),
                new Product("p3", "ws1", Collections.emptyList(), "C", "", "Cat", 8.0, 20.0, 20L, 5L)
        );

        List<Order> orders = Arrays.asList(
                new Order(
                        "o1",
                        OrderStatus.PENDING.name(),
                        OrderChannel.WHATSAPP.name(),
                        Collections.singletonList(new OrderItem("p1", "A", 2L, 10.0, 25.0)),
                        50.0,
                        20.0,
                        30.0,
                        todayTs
                ),
                new Order(
                        "o2",
                        OrderStatus.DELIVERED.name(),
                        OrderChannel.SOCIAL.name(),
                        Collections.singletonList(new OrderItem("p3", "C", 1L, 8.0, 20.0)),
                        20.0,
                        8.0,
                        12.0,
                        earlierMonthTs
                ),
                new Order(
                        "o3",
                        OrderStatus.CANCELLED.name(),
                        OrderChannel.PHONE.name(),
                        Collections.singletonList(new OrderItem("p1", "A", 4L, 10.0, 25.0)),
                        100.0,
                        40.0,
                        60.0,
                        todayTs
                ),
                new Order(
                        "o4",
                        OrderStatus.DELIVERED.name(),
                        OrderChannel.IN_PERSON.name(),
                        Collections.singletonList(new OrderItem("p3", "C", 2L, 8.0, 20.0)),
                        40.0,
                        16.0,
                        24.0,
                        lastMonthTs
                )
        );

        DashboardMetrics metrics = DashboardCalculator.compute(products, orders, nowCal.getTimeInMillis());

        assertEquals(50.0, metrics.getTodayRevenue(), 0.001);
        assertEquals(30.0, metrics.getTodayNetProfit(), 0.001);
        assertEquals(1, metrics.getTodayOrdersCount());

        assertEquals(70.0, metrics.getMonthRevenue(), 0.001);
        assertEquals(42.0, metrics.getMonthNetProfit(), 0.001);
        assertEquals(2, metrics.getMonthOrdersCount());
        assertEquals(60.0, metrics.getMonthMarginPercent(), 0.001);

        assertEquals(2, metrics.getLowStockProducts().size());
        assertEquals(1, metrics.getOutOfStockCount());
        assertTrue(products.get(0).hasLowStock());
        assertTrue(products.get(1).hasNoStock());
        assertFalse(products.get(2).needsAttention());
    }

    @Test
    public void starterGroceryCatalogIncludesAllRequestedStaplesWithValidMargins() {
        List<GrocerySeedItem> items = StarterGroceryCatalog.getItems();
        assertTrue(items.size() >= 12);

        Set<String> searchable = new HashSet<>();
        for (GrocerySeedItem item : items) {
            assertTrue(item.getSalePrice() > item.getUnitCost());
            assertTrue(item.getStockQuantity() > 0L);
            searchable.add((item.getName() + " " + item.getDescription()).toLowerCase(Locale.ROOT));
        }

        String[] requiredKeywords = {
                "leche", "arroz", "azúcar", "gaseosa", "piqueo",
                "agua", "harina", "mermelada", "mantequilla"
        };
        for (String keyword : requiredKeywords) {
            boolean found = false;
            for (String entry : searchable) {
                if (entry.contains(keyword)) {
                    found = true;
                    break;
                }
            }
            assertTrue("Missing starter grocery item for: " + keyword, found);
        }
    }

    @Test
    public void orderSummaryCalculatorSumsProductsCostsAndProfitsCorrectly() {
        Product leche = new Product("p1", "ws1", Collections.emptyList(), "Leche", "", "Lácteos", 0.95, 1.50, 10L, 3L);
        Product arroz = new Product("p2", "ws1", Collections.emptyList(), "Arroz", "", "Granos", 1.10, 1.75, 20L, 5L);
        Product agotado = new Product("p3", "ws1", Collections.emptyList(), "Sal", "", "Despensa", 0.40, 0.80, 0L, 2L);

        List<Product> catalog = Arrays.asList(leche, arroz, agotado);
        List<Product> available = OrderSummaryCalculator.filterAvailableProducts(catalog, "");
        assertEquals(2, available.size());

        Map<String, Long> quantities = new HashMap<>();
        quantities.put("p1", 3L);
        quantities.put("p2", 2L);

        List<OrderLineRequest> lines = OrderSummaryCalculator.buildSelectedLines(catalog, quantities);
        OrderPreviewTotals totals = OrderSummaryCalculator.calculateOrderTotals(lines);

        assertEquals(8.00, totals.getTotalRevenue(), 0.001);
        assertEquals(5.05, totals.getTotalCost(), 0.001);
        assertEquals(2.95, totals.getNetProfit(), 0.001);
        assertEquals(5L, totals.getTotalUnits());
        assertEquals(2, totals.getLineCount());

        assertTrue(OrderSummaryCalculator.canIncrement(leche, 9L));
        assertFalse(OrderSummaryCalculator.canIncrement(leche, 10L));
        assertTrue(OrderSummaryCalculator.canDecrement(1L));
        assertFalse(OrderSummaryCalculator.canDecrement(0L));
    }

    @Test
    public void inventoryAndMenuLogicValidateAndFilterCorrectly() {
        Product low = new Product("p1", "ws1", Collections.emptyList(), "Galletas", "", "Snacks", 0.60, 1.10, 4L, 5L);
        Product ok = new Product("p2", "ws1", Collections.emptyList(), "Agua", "", "Bebidas", 0.30, 0.75, 40L, 10L);
        List<Product> products = Arrays.asList(low, ok);

        assertEquals(1, InventoryLogic.countAttentionProducts(products));
        assertEquals(1, InventoryLogic.filterProducts(products, "", InventoryStockFilter.LOW_STOCK, "Todas").size());
        assertEquals(1, InventoryLogic.filterProducts(products, "agua", InventoryStockFilter.ALL, "Todas").size());

        ParsedProductInput validInput = InventoryLogic.validateProductForm(
                "Aceite 1L", "Botella", "Despensa", "1.80", "2.90", "15", "4"
        );
        assertTrue(validInput.isValid());
        assertEquals(2.90, validInput.getSalePrice(), 0.001);

        assertTrue(AppMenuOption.DASHBOARD.showsNewOrderButton());
        assertFalse(AppMenuOption.INVENTORY.showsNewOrderButton());
        assertTrue(AppMenuOption.INVENTORY.isSecondaryScreen());
        assertEquals(0, OrdersLogic.filterOrders(Collections.emptyList(), "", null).size());
    }
}
