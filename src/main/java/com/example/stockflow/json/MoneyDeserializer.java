package com.example.stockflow.json;

import com.example.stockflow.domain.Money;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;

import java.math.BigDecimal;

/** Reads {"amount":"12.50","currency":"USD"}; amount may be a string or a number (Jackson 3). */
public class MoneyDeserializer extends ValueDeserializer<Money> {

    @Override
    public Money deserialize(JsonParser parser, DeserializationContext context) {
        JsonNode node = context.readTree(parser);
        JsonNode amount = node.get("amount");
        JsonNode currency = node.get("currency");
        BigDecimal value = amount == null || amount.isNull() ? null : new BigDecimal(amount.asString());
        return new Money(value, currency == null || currency.isNull() ? null : currency.asString());
    }
}
