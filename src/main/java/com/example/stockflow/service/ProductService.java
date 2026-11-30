package com.example.stockflow.service;

import com.example.stockflow.domain.Product;
import com.example.stockflow.dto.ProductRequest;
import com.example.stockflow.dto.ProductResponse;
import com.example.stockflow.exception.BusinessException;
import com.example.stockflow.exception.NotFoundException;
import com.example.stockflow.mapper.ProductMapper;
import com.example.stockflow.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductMapper productMapper;

    @Transactional(readOnly = true)
    public Page<ProductResponse> findAll(String name, Pageable pageable) {
        Page<Product> page = StringUtils.hasText(name)
                ? productRepository.searchByName(name, pageable)
                : productRepository.findAll(pageable);
        return page.map(productMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ProductResponse get(Long id) {
        return productMapper.toResponse(find(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        if (productRepository.existsBySku(request.getSku())) {
            throw new BusinessException("DUPLICATE_SKU", "Product with SKU " + request.getSku() + " already exists");
        }
        Product product = productMapper.toEntity(request);
        return productMapper.toResponse(productRepository.save(product));
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = find(id);
        if (!product.getSku().equals(request.getSku()) && productRepository.existsBySku(request.getSku())) {
            throw new BusinessException("DUPLICATE_SKU", "Product with SKU " + request.getSku() + " already exists");
        }
        productMapper.update(request, product);
        return productMapper.toResponse(productRepository.save(product));
    }

    private Product find(Long id) {
        return productRepository.findById(id).orElseThrow(() -> NotFoundException.of("Product", id));
    }
}
