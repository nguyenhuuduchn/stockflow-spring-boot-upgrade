package com.example.stockflow.web;

import com.example.stockflow.config.JacksonConfig;
import com.example.stockflow.config.SecurityConfig;
import com.example.stockflow.domain.Money;
import com.example.stockflow.dto.ProductResponse;
import com.example.stockflow.exception.NotFoundException;
import com.example.stockflow.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import({JacksonConfig.class, SecurityConfig.class})
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @Test
    @WithMockUser
    void listsProducts() throws Exception {
        given(productService.findAll(isNull(), any(Pageable.class))).willReturn(onePage());

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(jsonPath("$.content[0].sku").value("SKU-001"))
                .andExpect(jsonPath("$.content[0].price.amount").value("7.50"))
                .andExpect(jsonPath("$.content[0].price.currency").value("USD"));
    }

    /** Spring 6 dropped trailing-slash matching; TrailingSlashFilter keeps "/api/products/" working. */
    @Test
    @WithMockUser
    void trailingSlashIsMatched() throws Exception {
        given(productService.findAll(isNull(), any(Pageable.class))).willReturn(onePage());

        mockMvc.perform(get("/api/products/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].sku").value("SKU-001"));
    }

    @Test
    @WithMockUser
    void returns404WhenProductIsMissing() throws Exception {
        given(productService.get(99L)).willThrow(NotFoundException.of("Product", 99L));

        mockMvc.perform(get("/api/products/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/products/99"));
    }

    @Test
    @WithMockUser(roles = {"USER", "ADMIN"})
    void returns400ForInvalidProduct() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"\",\"name\":\"Mug\",\"price\":{\"amount\":\"3.00\"}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        verifyNoInteractions(productService);
    }

    @Test
    @WithMockUser
    void userCannotCreateProducts() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousIsRejected() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isUnauthorized());
    }

    private static PageImpl<ProductResponse> onePage() {
        ProductResponse product = new ProductResponse();
        product.setId(1L);
        product.setSku("SKU-001");
        product.setName("Product 1");
        product.setPrice(Money.of("7.5", "USD"));
        product.setActive(true);
        return new PageImpl<>(Collections.singletonList(product), PageRequest.of(0, 20), 1);
    }
}
