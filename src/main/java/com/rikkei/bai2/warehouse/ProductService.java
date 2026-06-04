package com.rikkei.bai2.warehouse;

import java.util.Optional;

/**
 * Service quản lý tồn kho sản phẩm.
 *
 * Phân tích lỗi logic trong mã nguồn gốc:
 *
 * Lỗi 1: Quên gọi productRepository.save(product) sau khi cập nhật stockQuantity.
 *   - Hậu quả: Thay đổi tồn kho chỉ tồn tại trong bộ nhớ, không được lưu vào DB.
 *   - Sửa: Thêm productRepository.save(product) trước khi return.
 *
 * Lỗi 2 (nhỏ): Sử dụng IllegalStateException khi tồn kho âm.
 *   - Đề bài gợi ý nên dùng IllegalArgumentException vì đây là lỗi nghiệp vụ
 *     (người dùng yêu cầu trừ quá nhiều), không phải lỗi trạng thái hệ thống.
 *   - Tuy nhiên, cả hai đều hợp lệ tùy theo quan điểm thiết kế.
 *   - Giữ nguyên IllegalStateException vì nó phản ánh "trạng thái tồn kho không hợp lệ".
 */
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public int updateStock(String productId, int quantityChange) {
        Optional<Product> productOpt = productRepository.findById(productId);
        if (productOpt.isEmpty()) {
            throw new IllegalArgumentException("Product not found with ID: " + productId);
        }

        Product product = productOpt.get();
        int currentStock = product.getStockQuantity();
        int newStock = currentStock + quantityChange;

        if (newStock < 0) {
            throw new IllegalStateException("Resulting stock would be negative");
        }

        product.setStockQuantity(newStock);
        // Đã sửa: Gọi save để lưu thay đổi vào database
        productRepository.save(product);

        return newStock;
    }

    // ---- Inner classes / interfaces ----

    public static class Product {
        private String id;
        private int stockQuantity;

        public Product(String id, int stockQuantity) {
            this.id = id;
            this.stockQuantity = stockQuantity;
        }

        public String getId() { return id; }
        public int getStockQuantity() { return stockQuantity; }
        public void setStockQuantity(int stockQuantity) { this.stockQuantity = stockQuantity; }
    }

    public interface ProductRepository {
        Optional<Product> findById(String id);
        Product save(Product product);
    }
}
