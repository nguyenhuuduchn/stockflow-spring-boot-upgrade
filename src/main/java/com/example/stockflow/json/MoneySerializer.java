package com.example.stockflow.json;

import com.example.stockflow.domain.Money;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;

import java.io.IOException;
import java.math.RoundingMode;

/** Writes {"amount":"12.50","currency":"USD"}. */
public class MoneySerializer extends JsonSerializer<Money> {

    @Override
    public void serialize(Money value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
        gen.writeStartObject();
        gen.writeStringField("amount", value.getAmount() == null
                ? null : value.getAmount().setScale(2, RoundingMode.HALF_UP).toPlainString());
        gen.writeStringField("currency", value.getCurrency());
        gen.writeEndObject();
    }
}
