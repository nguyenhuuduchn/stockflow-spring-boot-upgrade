package com.example.stockflow.service;

import com.example.stockflow.domain.Money;
import com.example.stockflow.exception.BusinessException;
import com.example.stockflow.exception.NotFoundException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/** Fetches the latest supplier price: GET {app.supplier.base-url}/prices/{sku}. */
@Component
public class SupplierClient {

    private final RestClient restClient;

    public SupplierClient(@Qualifier("supplierRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public Money latestPrice(String sku) {
        try {
            Money price = restClient.get()
                    .uri("/prices/{sku}", sku)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(Money.class);
            if (price == null) {
                throw new BusinessException("SUPPLIER_EMPTY_RESPONSE", "Supplier returned no price for " + sku);
            }
            return price;
        } catch (HttpClientErrorException.NotFound e) {
            throw NotFoundException.of("Supplier price", sku);
        }
    }
}
