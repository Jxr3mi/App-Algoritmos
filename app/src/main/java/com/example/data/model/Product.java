package com.example.data.model;

import androidx.annotation.Keep;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.IgnoreExtraProperties;
import com.google.firebase.firestore.ServerTimestamp;
import java.util.ArrayList;
import java.util.List;

@Keep
@IgnoreExtraProperties
public class Product {
    @DocumentId
    private String id = "";
    private String workspaceId = "";
    private List<String> memberUids = new ArrayList<>();
    private String name = "";
    private String description = "";
    private String category = "";
    private double unitCost = 0.0;
    private double salePrice = 0.0;
    private long stockQuantity = 0L;
    private long lowStockThreshold = 5L;
    @ServerTimestamp
    private Timestamp createdAt;
    @ServerTimestamp
    private Timestamp updatedAt;

    public Product() {
    }

    public Product(
            String id,
            String workspaceId,
            List<String> memberUids,
            String name,
            String description,
            String category,
            double unitCost,
            double salePrice,
            long stockQuantity,
            long lowStockThreshold
    ) {
        this.id = id != null ? id : "";
        this.workspaceId = workspaceId != null ? workspaceId : "";
        this.memberUids = memberUids != null ? memberUids : new ArrayList<>();
        this.name = name != null ? name : "";
        this.description = description != null ? description : "";
        this.category = category != null ? category : "";
        this.unitCost = unitCost;
        this.salePrice = salePrice;
        this.stockQuantity = stockQuantity;
        this.lowStockThreshold = lowStockThreshold;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id != null ? id : "";
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId != null ? workspaceId : "";
    }

    public List<String> getMemberUids() {
        return memberUids;
    }

    public void setMemberUids(List<String> memberUids) {
        this.memberUids = memberUids != null ? memberUids : new ArrayList<>();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name != null ? name : "";
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description != null ? description : "";
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category != null ? category : "";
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

    public long getStockQuantity() {
        return stockQuantity;
    }

    public void setStockQuantity(long stockQuantity) {
        this.stockQuantity = stockQuantity;
    }

    public long getLowStockThreshold() {
        return lowStockThreshold;
    }

    public void setLowStockThreshold(long lowStockThreshold) {
        this.lowStockThreshold = lowStockThreshold;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Timestamp updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Exclude
    public boolean hasLowStock() {
        return stockQuantity >= 1L && stockQuantity <= lowStockThreshold;
    }

    @Exclude
    public boolean hasNoStock() {
        return stockQuantity <= 0L;
    }

    @Exclude
    public boolean needsAttention() {
        return stockQuantity <= lowStockThreshold;
    }

    @Exclude
    public double unitProfit() {
        return salePrice - unitCost;
    }

    @Exclude
    public double marginPercent() {
        if (salePrice <= 0.0) {
            return 0.0;
        }
        return ((salePrice - unitCost) / salePrice) * 100.0;
    }
}
