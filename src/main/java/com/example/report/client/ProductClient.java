// File: src/main/java/com/example/report/client/ProductClient.java
package com.example.report.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.io.entity.EntityUtils;

public class ProductClient {
    private static final String BASE_URL = "http://localhost:3001/product-service/products/";
    private static final ObjectMapper mapper = new ObjectMapper();

    public static JsonNode getProductById(int id, String token) {
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpGet request = new HttpGet(BASE_URL + id);
            request.setHeader("Authorization", "Bearer " + token);
            var response = client.execute(request);
            if (response.getCode() == 200) {
                String json = EntityUtils.toString(response.getEntity());
                return mapper.readTree(json);
            }
        } catch (Exception e) {
            System.err.println("ProductClient error: " + e.getMessage());
        }
        return null;
    }
}