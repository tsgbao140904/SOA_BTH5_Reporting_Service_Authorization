// File: src/main/java/com/example/report/client/OrderClient.java
package com.example.report.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.io.entity.EntityUtils;

public class OrderClient {
    private static final String BASE_URL = "http://localhost:3002/order-service/orders/";
    private static final ObjectMapper mapper = new ObjectMapper();

    /**
     * Lấy thông tin đơn hàng từ order-service
     * @param id orderId
     * @param token JWT token (Bearer)
     * @return JsonNode hoặc null nếu lỗi / không tìm thấy
     */
    public static JsonNode getOrderById(int id, String token) {
        if (token == null || token.trim().isEmpty()) {
            System.err.println("[OrderClient] Token is missing!");
            return null;
        }

        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpGet request = new HttpGet(BASE_URL + id);
            request.setHeader("Content-Type", "application/json");
            request.setHeader("Authorization", "Bearer " + token.trim());

            var response = client.execute(request);
            int statusCode = response.getCode();

            if (statusCode == 200) {
                String json = EntityUtils.toString(response.getEntity());
                return mapper.readTree(json);
            } else if (statusCode == 404) {
                System.out.println("[OrderClient] Order not found: " + id);
                return null;
            } else {
                System.err.println("[OrderClient] HTTP Error: " + statusCode);
                return null;
            }
        } catch (Exception e) {
            System.err.println("[OrderClient] Exception: " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }
}