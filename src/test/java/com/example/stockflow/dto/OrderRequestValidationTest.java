package com.example.stockflow.dto;

import com.example.stockflow.domain.Money;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Order lines are validated through {@code List<@Valid Line>} (Hibernate Validator 9.1 deprecates {@code @Valid} on the list). */
class OrderRequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @Test
    void validatesEachSalesOrderLine() {
        SalesOrderRequest.Line line = new SalesOrderRequest.Line();
        line.setSku("");
        line.setQuantity(0);
        SalesOrderRequest request = new SalesOrderRequest();
        request.setCustomerName("Ann");
        request.setWarehouseCode("HAN");
        request.setLines(List.of(line));

        assertThat(paths(validator.validate(request))).containsExactlyInAnyOrder("lines[0].sku", "lines[0].quantity");
    }

    @Test
    void validatesEachPurchaseOrderLineAndItsPrice() {
        PurchaseOrderRequest.Line line = new PurchaseOrderRequest.Line();
        line.setSku("SKU-005");
        line.setQuantity(1);
        line.setUnitPrice(new Money(null, "USD"));
        PurchaseOrderRequest request = new PurchaseOrderRequest();
        request.setSupplierId(1L);
        request.setWarehouseCode("DAD");
        request.setLines(List.of(line));

        assertThat(paths(validator.validate(request))).containsExactly("lines[0].unitPrice.amount");
    }

    private static List<String> paths(Set<? extends ConstraintViolation<?>> violations) {
        return violations.stream().map(v -> v.getPropertyPath().toString()).toList();
    }
}
