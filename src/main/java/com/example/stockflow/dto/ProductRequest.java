package com.example.stockflow.dto;

import com.example.stockflow.domain.Money;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
public class ProductRequest {

    @NotBlank
    @Size(max = 64)
    private String sku;

    @NotBlank
    private String name;

    @NotNull
    @Valid
    private Money price;

    private Map<String, Object> attributes = new HashMap<>();

    private Boolean active;
}
