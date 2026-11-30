package com.example.stockflow.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class SalesOrderRequest {

    @NotBlank
    private String customerName;

    @NotBlank
    private String warehouseCode;

    @NotEmpty
    @Valid
    private List<Line> lines = new ArrayList<>();

    @Getter
    @Setter
    @NoArgsConstructor
    public static class Line {

        @NotBlank
        private String sku;

        @NotNull
        @Min(1)
        private Integer quantity;
    }
}
