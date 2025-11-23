// File: src/main/java/com/example/report/controller/ReportingController.java
package com.example.report.controller;

import com.example.report.client.OrderClient;
import com.example.report.client.ProductClient;
import com.example.report.model.OrderReport;
import com.example.report.model.ProductReport;
import com.example.report.util.DBConnection;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ReportingController extends HttpServlet {
    private final ObjectMapper mapper = new ObjectMapper();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json");
        String path = req.getPathInfo();
        String token = extractToken(req);

        if (token == null && !isPublicPath(path)) {
            sendError(resp, 401, "Missing Authorization header");
            return;
        }

        try (Connection conn = DBConnection.getConnection()) {
            if ("/products".equals(path) || path == null) {
                resp.getWriter().write(mapper.writeValueAsString(getAllProductReports(conn)));
            }
            else if (path != null && path.matches("/products/\\d+")) {
                int id = Integer.parseInt(path.substring(10));
                ProductReport r = getProductReportById(conn, id);
                if (r != null) {
                    resp.getWriter().write(mapper.writeValueAsString(r));
                } else {
                    sendError(resp, 404, "Product report not found");
                }
            }
            else if ("/orders".equals(path)) {
                resp.getWriter().write(mapper.writeValueAsString(getAllOrderReports(conn)));
            }
            else if (path != null && path.matches("/orders/\\d+")) {
                int id = Integer.parseInt(path.substring(8));
                OrderReport r = getOrderReportById(conn, id);
                if (r != null) {
                    resp.getWriter().write(mapper.writeValueAsString(r));
                } else {
                    sendError(resp, 404, "Order report not found");
                }
            }
            else {
                sendError(resp, 404, "Endpoint not found");
            }
        } catch (Exception e) {
            sendError(resp, 500, "Database error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json");
        String path = req.getPathInfo();
        String token = extractToken(req);

        if (token == null) {
            sendError(resp, 401, "Authorization header is required");
            return;
        }

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);

            if ("/products".equals(path)) {
                createAllProductReports(conn, token);
                sendSuccess(resp, "All product reports created");
            }
            else if ("/orders".equals(path)) {
                JsonNode input = mapper.readTree(req.getInputStream());
                if (!input.has("orderId")) {
                    sendError(resp, 400, "Field 'orderId' is required");
                    conn.rollback();
                    return;
                }
                int orderId = input.get("orderId").asInt();
                createOrderReport(conn, orderId, token);
                sendSuccess(resp, "Report created for order " + orderId);
            }
            else {
                sendError(resp, 400, "Invalid endpoint");
                conn.rollback();
                return;
            }

            conn.commit();
        } catch (Exception e) {
            sendError(resp, 500, "Failed to create report: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo();
        String token = extractToken(req);

        if (token == null) {
            sendError(resp, 401, "Authorization required");
            return;
        }

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);

            if (path != null && path.matches("/products/\\d+")) {
                int id = Integer.parseInt(path.substring(10));
                deleteProductReport(conn, id);
            }
            else if (path != null && path.matches("/orders/\\d+")) {
                int id = Integer.parseInt(path.substring(8));
                deleteOrderReport(conn, id);
            }
            else {
                sendError(resp, 400, "Invalid delete path");
                conn.rollback();
                return;
            }

            conn.commit();
            resp.setStatus(204);
        } catch (Exception e) {
            sendError(resp, 500, "Delete failed: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // === HELPER METHODS ===

    private void createOrderReport(Connection conn, int orderId, String token) throws Exception {
        JsonNode order = OrderClient.getOrderById(orderId, token);
        if (order == null || !order.has("totalAmount") || !order.has("items")) {
            throw new Exception("Order not found or invalid response from order-service");
        }

        BigDecimal revenue = order.get("totalAmount").decimalValue();
        BigDecimal cost = BigDecimal.ZERO;

        for (JsonNode item : order.get("items")) {
            int pid = item.get("productId").asInt();
            int qty = item.get("quantity").asInt();

            JsonNode product = ProductClient.getProductById(pid, token);
            BigDecimal unitCost = BigDecimal.ZERO;
            if (product != null && product.has("costPrice")) {
                unitCost = product.get("costPrice").decimalValue();
            }
            cost = cost.add(unitCost.multiply(BigDecimal.valueOf(qty)));
        }

        BigDecimal profit = revenue.subtract(cost);

        String sql = "INSERT INTO orders_reports (order_id, total_revenue, total_cost, total_profit) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, orderId);
            ps.setBigDecimal(2, revenue);
            ps.setBigDecimal(3, cost);
            ps.setBigDecimal(4, profit);
            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    int reportId = rs.getInt(1);
                    createProductReportsForOrder(conn, orderId, reportId, order, token);
                }
            }
        }
    }

    private void createProductReportsForOrder(Connection conn, int orderId, int reportId, JsonNode order, String token) throws Exception {
        String sql = "INSERT INTO product_reports (order_report_id, product_id, total_sold, revenue, cost, profit) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (JsonNode item : order.get("items")) {
                int pid = item.get("productId").asInt();
                int qty = item.get("quantity").asInt();
                BigDecimal unitPrice = item.has("unitPrice") ? item.get("unitPrice").decimalValue() : BigDecimal.ZERO;
                BigDecimal revenue = unitPrice.multiply(BigDecimal.valueOf(qty));

                JsonNode product = ProductClient.getProductById(pid, token);
                BigDecimal unitCost = BigDecimal.ZERO;
                if (product != null && product.has("costPrice")) {
                    unitCost = product.get("costPrice").decimalValue();
                }
                BigDecimal cost = unitCost.multiply(BigDecimal.valueOf(qty));
                BigDecimal profit = revenue.subtract(cost);

                ps.setInt(1, reportId);
                ps.setInt(2, pid);
                ps.setInt(3, qty);
                ps.setBigDecimal(4, revenue);
                ps.setBigDecimal(5, cost);
                ps.setBigDecimal(6, profit);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void createAllProductReports(Connection conn, String token) throws Exception {
        String sql = "SELECT DISTINCT order_id FROM order_items";
        try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                int orderId = rs.getInt("order_id");
                if (!orderReportExists(conn, orderId)) {
                    createOrderReport(conn, orderId, token);
                }
            }
        }
    }

    private boolean orderReportExists(Connection conn, int orderId) throws SQLException {
        String sql = "SELECT 1 FROM orders_reports WHERE order_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // === GET / DELETE / MAP ===
    private List<OrderReport> getAllOrderReports(Connection conn) throws SQLException {
        List<OrderReport> list = new ArrayList<>();
        String sql = "SELECT * FROM orders_reports ORDER BY id DESC";
        try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) list.add(mapOrderReport(rs));
        }
        return list;
    }

    private OrderReport getOrderReportById(Connection conn, int id) throws SQLException {
        String sql = "SELECT * FROM orders_reports WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapOrderReport(rs) : null;
            }
        }
    }

    private List<ProductReport> getAllProductReports(Connection conn) throws SQLException {
        List<ProductReport> list = new ArrayList<>();
        String sql = "SELECT * FROM product_reports ORDER BY id";
        try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) list.add(mapProductReport(rs));
        }
        return list;
    }

    private ProductReport getProductReportById(Connection conn, int id) throws SQLException {
        String sql = "SELECT * FROM product_reports WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapProductReport(rs) : null;
            }
        }
    }

    private void deleteOrderReport(Connection conn, int id) throws SQLException {
        String sql = "DELETE FROM orders_reports WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    private void deleteProductReport(Connection conn, int id) throws SQLException {
        String sql = "DELETE FROM product_reports WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    private OrderReport mapOrderReport(ResultSet rs) throws SQLException {
        OrderReport r = new OrderReport();
        r.setId(rs.getInt("id"));
        r.setOrderId(rs.getInt("order_id"));
        r.setTotalRevenue(rs.getBigDecimal("total_revenue"));
        r.setTotalCost(rs.getBigDecimal("total_cost"));
        r.setTotalProfit(rs.getBigDecimal("total_profit"));
        return r;
    }

    private ProductReport mapProductReport(ResultSet rs) throws SQLException {
        ProductReport r = new ProductReport();
        r.setId(rs.getInt("id"));
        r.setOrderReportId(rs.getInt("order_report_id"));
        r.setProductId(rs.getInt("product_id"));
        r.setTotalSold(rs.getInt("total_sold"));
        r.setRevenue(rs.getBigDecimal("revenue"));
        r.setCost(rs.getBigDecimal("cost"));
        r.setProfit(rs.getBigDecimal("profit"));
        return r;
    }

    // === UTILS ===
    private String extractToken(HttpServletRequest req) {
        String authHeader = req.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7).trim();
        }
        return null;
    }

    private boolean isPublicPath(String path) {
        return path == null || path.equals("/") || path.contains("favicon");
    }

    private void sendSuccess(HttpServletResponse resp, String message) throws IOException {
        resp.setStatus(201);
        resp.getWriter().write("{\"message\":\"" + message + "\"}");
    }

    private void sendError(HttpServletResponse resp, int status, String message) throws IOException {
        resp.setStatus(status);
        resp.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}