package com.example.stockflow.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Getter
@Setter
@NoArgsConstructor
public class StockAdjustRequest {

    @NotBlank
    private String sku;

    @NotBlank
    private String warehouseCode;

    /** Positive to add stock, negative to remove it. */
    @NotNull
    private Integer delta;

    @NotBlank
    private String reason;
}
