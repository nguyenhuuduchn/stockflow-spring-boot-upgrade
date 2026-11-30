package com.example.stockflow.web;

import com.example.stockflow.dto.StockAdjustRequest;
import com.example.stockflow.dto.StockLevelResponse;
import com.example.stockflow.service.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class StockController {

    private final StockService stockService;

    @GetMapping("/warehouses/{code}/stock")
    public List<StockLevelResponse> stock(@PathVariable String code) {
        return stockService.stockLevels(code);
    }

    @PostMapping("/stock/adjust")
    public StockLevelResponse adjust(@Valid @RequestBody StockAdjustRequest request) {
        return stockService.adjust(request);
    }
}
