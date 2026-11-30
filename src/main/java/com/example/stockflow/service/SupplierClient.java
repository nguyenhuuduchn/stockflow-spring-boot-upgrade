package com.example.stockflow.service;

import com.example.stockflow.domain.Money;
import com.example.stockflow.exception.BusinessException;
import com.example.stockflow.exception.NotFoundException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.Collections;

/** Fetches the latest supplier price: GET {app.supplier.base-url}/prices/{sku}. */
@Component
public class SupplierClient {

    private final RestTemplate restTemplate;

    public SupplierClient(@Qualifier("supplierRestTemplate") RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public Money latestPrice(String sku) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        try {
            ResponseEntity<Money> response = restTemplate.exchange(
                    "/prices/{sku}", HttpMethod.GET, new HttpEntity<Void>(headers), Money.class, sku);
            if (response.getBody() == null) {
                throw new BusinessException("SUPPLIER_EMPTY_RESPONSE", "Supplier returned no price for " + sku);
            }
            return response.getBody();
        } catch (HttpClientErrorException.NotFound e) {
            throw NotFoundException.of("Supplier price", sku);
        }
    }
}
