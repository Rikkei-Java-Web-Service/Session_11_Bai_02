package com.rikkei.bai2.warehouse;

import com.rikkei.bai2.warehouse.ProductService.Product;
import com.rikkei.bai2.warehouse.ProductService.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Lớp kiểm thử cho ProductService sử dụng JUnit 5, Mockito và AssertJ.
 *
 * Phân tích lỗi logic trong phương thức updateStock gốc:
 *
 * Lỗi 1: Không gọi productRepository.save(product) sau khi cập nhật stockQuantity
 *   - Hậu quả: Dữ liệu tồn kho bị sai lệch giữa bộ nhớ và database
 *   - Nguyên nhân: Quên dòng save, chỉ cập nhật object trong memory
 *   - Fix: Thêm productRepository.save(product) trước khi return
 *
 * Lỗi 2: Kiểu exception khi tồn kho âm (IllegalStateException vs IllegalArgumentException)
 *   - IllegalStateException: phản ánh trạng thái hệ thống không cho phép
 *   - IllegalArgumentException: phản ánh đầu vào không hợp lệ
 *   - Cả hai đều chấp nhận được, giữ nguyên IllegalStateException
 *
 * Tổng cộng: 2 lỗi logic trong phương thức updateStock
 */
@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    private ProductService productService;

    @BeforeEach
    void setUp() {
        productService = new ProductService(productRepository);
    }

    // ============================================================
    // Test Case 1: Happy Path - Thêm số lượng hợp lệ
    // ============================================================

    @Test
    @DisplayName("TC1: Thêm 10 sản phẩm vào tồn kho hiện có 20 -> trả về 30")
    void shouldIncreaseStock_whenAddingValidQuantity() {
        // Arrange
        String productId = "P001";
        Product product = new Product(productId, 20);
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenReturn(product);

        // Act
        int newStock = productService.updateStock(productId, 10);

        // Assert
        assertThat(newStock).isEqualTo(30);
        assertThat(product.getStockQuantity()).isEqualTo(30);
        verify(productRepository).findById(productId);
        verify(productRepository).save(product);
    }

    // ============================================================
    // Test Case 2: Happy Path - Trừ số lượng hợp lệ
    // ============================================================

    @Test
    @DisplayName("TC2: Trừ 5 sản phẩm từ tồn kho 20 -> trả về 15")
    void shouldDecreaseStock_whenSubtractingValidQuantity() {
        // Arrange
        String productId = "P002";
        Product product = new Product(productId, 20);
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenReturn(product);

        // Act
        int newStock = productService.updateStock(productId, -5);

        // Assert
        assertThat(newStock).isEqualTo(15);
        assertThat(product.getStockQuantity()).isEqualTo(15);
        verify(productRepository).save(product);
    }

    @Test
    @DisplayName("TC2b: Trừ hết toàn bộ tồn kho (20 - 20 = 0) -> trả về 0")
    void shouldAllowZeroStock_whenSubtractingExactStock() {
        // Arrange
        String productId = "P003";
        Product product = new Product(productId, 20);
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenReturn(product);

        // Act
        int newStock = productService.updateStock(productId, -20);

        // Assert
        assertThat(newStock).isEqualTo(0);
        verify(productRepository).save(product);
    }

    // ============================================================
    // Test Case 3: Unhappy Path - Trừ quá tồn kho hiện có
    // ============================================================

    @Test
    @DisplayName("TC3: Trừ 25 từ tồn kho 20 -> ném IllegalStateException")
    void shouldThrowException_whenSubtractingMoreThanAvailableStock() {
        // Arrange
        String productId = "P004";
        Product product = new Product(productId, 20);
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));

        // Act & Assert
        assertThatThrownBy(() -> productService.updateStock(productId, -25))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Resulting stock would be negative");

        // Verify: save KHÔNG được gọi khi có lỗi
        verify(productRepository, never()).save(any(Product.class));
    }

    // ============================================================
    // Test Case 4: Unhappy Path - Sản phẩm không tồn tại
    // ============================================================

    @Test
    @DisplayName("TC4: Cập nhật tồn kho cho sản phẩm không tồn tại -> ném IllegalArgumentException")
    void shouldThrowException_whenProductDoesNotExist() {
        // Arrange
        String productId = "P999";
        when(productRepository.findById(productId)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> productService.updateStock(productId, 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Product not found with ID: " + productId);

        // Verify: save KHÔNG được gọi khi sản phẩm không tồn tại
        verify(productRepository, never()).save(any(Product.class));
    }

    // ============================================================
    // Test Case 5: Kiểm tra save được gọi đúng cách
    // ============================================================

    @Test
    @DisplayName("TC5: Verify productRepository.save() được gọi đúng 1 lần với đúng product")
    void shouldCallSaveExactlyOnce_whenUpdateIsSuccessful() {
        // Arrange
        String productId = "P005";
        Product product = new Product(productId, 50);
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenReturn(product);

        // Act
        productService.updateStock(productId, 15);

        // Assert
        verify(productRepository, times(1)).save(product);
        assertThat(product.getStockQuantity()).isEqualTo(65);
    }

    @Test
    @DisplayName("TC5b: Verify thứ tự gọi: findById trước, save sau")
    void shouldCallFindByIdBeforeSave() {
        // Arrange
        String productId = "P006";
        Product product = new Product(productId, 10);
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenReturn(product);

        // Act
        productService.updateStock(productId, 5);

        // Assert - Verify thứ tự gọi
        var inOrder = inOrder(productRepository);
        inOrder.verify(productRepository).findById(productId);
        inOrder.verify(productRepository).save(product);
    }
}
