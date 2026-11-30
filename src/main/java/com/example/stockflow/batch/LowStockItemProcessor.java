package com.example.stockflow.batch;

import com.example.stockflow.domain.StockItem;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Component;

@Component
public class LowStockItemProcessor implements ItemProcessor<StockItem, LowStockLine> {

    @Override
    public LowStockLine process(StockItem item) {
        LowStockLine line = new LowStockLine();
        line.setWarehouseCode(item.getWarehouse().getCode());
        line.setSku(item.getProduct().getSku());
        line.setProductName(item.getProduct().getName());
        line.setQuantity(item.getQuantity());
        line.setReorderLevel(item.getReorderLevel());
        line.setShortfall(item.getReorderLevel() - item.getQuantity());
        return line;
    }
}
