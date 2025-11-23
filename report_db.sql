CREATE DATABASE IF NOT EXISTS report_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE report_db;

-- BẢNG BÁO CÁO ĐƠN HÀNG
CREATE TABLE orders_reports (
                                id INT AUTO_INCREMENT PRIMARY KEY,
                                order_id INT NOT NULL UNIQUE,
                                total_revenue DECIMAL(18, 2) NOT NULL,
                                total_cost DECIMAL(18, 2) NOT NULL,
                                total_profit DECIMAL(18, 2) NOT NULL,
                                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                                INDEX idx_order_id (order_id)
);

-- BẢNG BÁO CÁO SẢN PHẨM
CREATE TABLE product_reports (
                                 id INT AUTO_INCREMENT PRIMARY KEY,
                                 order_report_id INT NOT NULL,
                                 product_id INT NOT NULL,
                                 total_sold INT NOT NULL,
                                 revenue DECIMAL(18, 2) NOT NULL,
                                 cost DECIMAL(18, 2) NOT NULL,
                                 profit DECIMAL(18, 2) NOT NULL,
                                 FOREIGN KEY (order_report_id) REFERENCES orders_reports(id) ON DELETE CASCADE,
                                 INDEX idx_product_id (product_id)
);