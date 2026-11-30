package com.example.stockflow.autoconfigure;

import com.example.stockflow.domain.StockMovement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Logs every saved StockMovement. Created only by {@link AuditAutoConfiguration}. */
public class AuditLogger {

    private static final Logger log = LoggerFactory.getLogger("AUDIT");

    public void log(StockMovement movement) {
        log.info("movement id={} type={} sku={} warehouse={} quantity={} reason='{}' reference={}",
                movement.getId(), movement.getType(), movement.getProduct().getSku(),
                movement.getWarehouse().getCode(), movement.getQuantity(),
                movement.getReason(), movement.getReference());
    }
}
