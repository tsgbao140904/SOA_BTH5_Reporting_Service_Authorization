// File: src/main/java/com/example/report/filter/JWTFilter.java
package com.example.report.filter;

import com.example.report.util.JWTUtil;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;

public class JWTFilter implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;

        String path = req.getRequestURI();
        // Cho phép truy cập trang chủ hoặc favicon
        if (path.equals("/reporting-service/") || path.contains("favicon")) {
            chain.doFilter(request, response);
            return;
        }

        String authHeader = req.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            res.setStatus(401);
            res.setContentType("application/json");
            res.getWriter().write("{\"error\":\"Missing or invalid Authorization header\"}");
            return;
        }

        String token = authHeader.substring(7);
        String username = JWTUtil.validateToken(token);
        if (username != null) {
            // Gắn token vào request để controller dùng
            req.setAttribute("jwt_token", token);
            chain.doFilter(request, response);
        } else {
            res.setStatus(401);
            res.setContentType("application/json");
            res.getWriter().write("{\"error\":\"Invalid or expired token\"}");
        }
    }
}