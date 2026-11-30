package com.example.stockflow.dto;

import com.example.stockflow.domain.Money;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
public class ProductResponse {

    private Long id;
    private String sku;
    private String name;
    private Money price;
    private Map<String, Object> attributes;
    private boolean active;
}
