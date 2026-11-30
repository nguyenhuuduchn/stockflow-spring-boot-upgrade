package com.example.stockflow.json;

import com.example.stockflow.domain.Money;
import com.fasterxml.jackson.databind.module.SimpleModule;

public class MoneyModule extends SimpleModule {

    public MoneyModule() {
        super("MoneyModule");
        addSerializer(Money.class, new MoneySerializer());
        addDeserializer(Money.class, new MoneyDeserializer());
    }
}
