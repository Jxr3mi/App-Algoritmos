package com.example.data.model;

import androidx.annotation.Keep;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.IgnoreExtraProperties;

@Keep
@IgnoreExtraProperties
public class OrderItem {
    private String productId = "";
    private String productName = "";
    private long quantity = 1L;
    private double unitCost = 0.0;
    private double salePrice = 0.0;

    public OrderItem() {
    }

    public OrderItem(String productId, String productName, long quantity, double unitCost, double salePrice) {
        this.productId = productId != null ? productId : "";
        this.productName = productName != null ? productName : "";
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.salePrice = salePrice;
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId != null ? productId : "";
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName != null ? productName : "";
    }

    public long getQuantity() {
        return quantity;
    }

    public void setQuantity(long quantity) {
        this.quantity = quantity;
    }

    public double getUnitCost() {
        return unitCost;
    }

    public void setUnitCost(double unitCost) {
        this.unitCost = unitCost;
    }

    public double getSalePrice() {
        return salePrice;
    }

    public void setSalePrice(double salePrice) {
        this.salePrice = salePrice;
    }

    @Exclude
    public double lineRevenue() {
        return salePrice * quantity;
    }

    @Exclude
    public double lineCost() {
        return unitCost * quantity;
    }

    @Exclude
    public double lineProfit() {
        return (salePrice - unitCost) * quantity;
    }
}
