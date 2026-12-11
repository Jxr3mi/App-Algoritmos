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
public class Order {
    @DocumentId
    private String id = "";
    private String workspaceId = "";
    private List<String> memberUids = new ArrayList<>();
    private String createdByUid = "";
    private String customerName = "";
    private String customerContact = "";
    private String channel = OrderChannel.WHATSAPP.name();
    private String status = OrderStatus.PENDING.name();
    private String notes = "";
    private List<OrderItem> items = new ArrayList<>();
    private double totalRevenue = 0.0;
    private double totalCost = 0.0;
    private double netProfit = 0.0;
    private boolean stockDeducted = true;
    @ServerTimestamp
    private Timestamp createdAt;
    @ServerTimestamp
    private Timestamp updatedAt;

    public Order() {
    }

    public Order(
            String id,
            String status,
            String channel,
            List<OrderItem> items,
            double totalRevenue,
            double totalCost,
            double netProfit,
            Timestamp createdAt
    ) {
        this.id = id != null ? id : "";
        this.status = status != null ? status : OrderStatus.PENDING.name();
        this.channel = channel != null ? channel : OrderChannel.WHATSAPP.name();
        this.items = items != null ? items : new ArrayList<>();
        this.totalRevenue = totalRevenue;
        this.totalCost = totalCost;
        this.netProfit = netProfit;
        this.createdAt = createdAt;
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

    public String getCreatedByUid() {
        return createdByUid;
    }

    public void setCreatedByUid(String createdByUid) {
        this.createdByUid = createdByUid != null ? createdByUid : "";
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName != null ? customerName : "";
    }

    public String getCustomerContact() {
        return customerContact;
    }

    public void setCustomerContact(String customerContact) {
        this.customerContact = customerContact != null ? customerContact : "";
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel != null ? channel : OrderChannel.WHATSAPP.name();
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status != null ? status : OrderStatus.PENDING.name();
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes != null ? notes : "";
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public void setItems(List<OrderItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }

    public double getTotalRevenue() {
        return totalRevenue;
    }

    public void setTotalRevenue(double totalRevenue) {
        this.totalRevenue = totalRevenue;
    }

    public double getTotalCost() {
        return totalCost;
    }

    public void setTotalCost(double totalCost) {
        this.totalCost = totalCost;
    }

    public double getNetProfit() {
        return netProfit;
    }

    public void setNetProfit(double netProfit) {
        this.netProfit = netProfit;
    }

    public boolean getStockDeducted() {
        return stockDeducted;
    }

    public void setStockDeducted(boolean stockDeducted) {
        this.stockDeducted = stockDeducted;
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
    public OrderChannel channelEnum() {
        return OrderChannel.fromRaw(channel);
    }

    @Exclude
    public OrderStatus statusEnum() {
        return OrderStatus.fromRaw(status);
    }
}
