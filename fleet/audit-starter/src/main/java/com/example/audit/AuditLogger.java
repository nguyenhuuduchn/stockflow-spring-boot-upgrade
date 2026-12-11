package com.example.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AuditLogger {
    private static final Logger log = LoggerFactory.getLogger("audit");

    public void record(String what) {
        log.info("AUDIT {}", what);
    }
}
