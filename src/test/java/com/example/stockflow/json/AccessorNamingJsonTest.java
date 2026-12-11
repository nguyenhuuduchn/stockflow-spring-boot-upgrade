package com.example.stockflow.json;

import com.example.stockflow.config.JacksonConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.boot.test.json.JacksonTester;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Jackson 3 names getters differently from Jackson 2, and spring.jackson.use-jackson2-defaults does not change that.
 * Without {@link LegacyAccessorNaming} this writes {"ECommerce":"shop","URL":"http://x"} and drops xSource.
 */
@JsonTest
@Import(JacksonConfig.class)
class AccessorNamingJsonTest {

    /** Getter shapes found in real DTOs; StockFlow's own DTOs have none of them. */
    public static class Header {
        private String xSource;

        public String getECommerce() {
            return "shop";
        }

        public String getURL() {
            return "http://x";
        }

        public String getxSource() {
            return xSource;
        }

        public void setxSource(String xSource) {
            this.xSource = xSource;
        }
    }

    @Autowired
    private JacksonTester<Header> json;

    @Test
    void writesJackson2Names() throws Exception {
        Header header = new Header();
        header.setxSource("api");

        assertThat(json.write(header)).isEqualToJson("{\"ecommerce\":\"shop\",\"url\":\"http://x\",\"xSource\":\"api\"}");
    }

    @Test
    void readsJackson2Names() throws Exception {
        assertThat(json.parseObject("{\"xSource\":\"api\"}").getxSource()).isEqualTo("api");
    }
}
