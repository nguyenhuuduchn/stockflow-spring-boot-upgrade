package com.example.stockflow.json;

import com.example.stockflow.domain.Money;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.math.BigDecimal;

/** Reads {"amount":"12.50","currency":"USD"}; amount may be a string or a number. */
public class MoneyDeserializer extends JsonDeserializer<Money> {

    @Override
    public Money deserialize(JsonParser parser, DeserializationContext ctxt) throws IOException {
        JsonNode node = parser.getCodec().readTree(parser);
        JsonNode amount = node.get("amount");
        JsonNode currency = node.get("currency");
        BigDecimal value = amount == null || amount.isNull() ? null : new BigDecimal(amount.asText());
        return new Money(value, currency == null || currency.isNull() ? null : currency.asText());
    }
}
