// File: src/main/java/com/example/report/model/ProductReport.java
package com.example.report.model;

import java.math.BigDecimal;

public class ProductReport {
    private int id;
    private int orderReportId;
    private int productId;
    private int totalSold;
    private BigDecimal revenue;
    private BigDecimal cost;
    private BigDecimal profit;

    // Getters & Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getOrderReportId() { return orderReportId; }
    public void setOrderReportId(int orderReportId) { this.orderReportId = orderReportId; }
    public int getProductId() { return productId; }
    public void setProductId(int productId) { this.productId = productId; }
    public int getTotalSold() { return totalSold; }
    public void setTotalSold(int totalSold) { this.totalSold = totalSold; }
    public BigDecimal getRevenue() { return revenue; }
    public void setRevenue(BigDecimal revenue) { this.revenue = revenue; }
    public BigDecimal getCost() { return cost; }
    public void setCost(BigDecimal cost) { this.cost = cost; }
    public BigDecimal getProfit() { return profit; }
    public void setProfit(BigDecimal profit) { this.profit = profit; }
}