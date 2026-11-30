package com.example.stockflow.json;

import com.example.stockflow.config.JacksonConfig;
import com.example.stockflow.domain.Money;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.boot.test.json.JacksonTester;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

@JsonTest
@Import(JacksonConfig.class)
class MoneyJsonTest {

    @Autowired
    private JacksonTester<Money> json;

    @Test
    void serializesAmountAsStringWithScaleTwo() throws Exception {
        assertThat(json.write(Money.of("12.5", "USD")))
                .isEqualToJson("{\"amount\":\"12.50\",\"currency\":\"USD\"}");
    }

    @Test
    void roundTrips() throws Exception {
        Money original = Money.of("99.99", "EUR");

        Money copy = json.parseObject(json.write(original).getJson());

        assertThat(copy).isEqualTo(original);
    }

    @Test
    void acceptsNumericAmount() throws Exception {
        Money money = json.parseObject("{\"amount\":3.1,\"currency\":\"VND\"}");

        assertThat(money).isEqualTo(Money.of("3.10", "VND"));
    }
}
