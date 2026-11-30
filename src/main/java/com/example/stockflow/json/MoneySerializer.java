package com.example.stockflow.json;

import com.example.stockflow.domain.Money;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

import java.math.RoundingMode;

/** Writes {"amount":"12.50","currency":"USD"} (Jackson 3). */
public class MoneySerializer extends ValueSerializer<Money> {

    @Override
    public void serialize(Money value, JsonGenerator gen, SerializationContext context) {
        gen.writeStartObject();
        gen.writeStringProperty("amount", value.getAmount() == null
                ? null : value.getAmount().setScale(2, RoundingMode.HALF_UP).toPlainString());
        gen.writeStringProperty("currency", value.getCurrency());
        gen.writeEndObject();
    }
}
