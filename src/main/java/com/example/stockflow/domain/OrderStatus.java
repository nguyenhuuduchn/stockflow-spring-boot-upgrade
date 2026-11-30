package com.example.stockflow.domain;

/** Shared by sales orders (DRAFT, CONFIRMED, CANCELLED) and purchase orders (DRAFT, RECEIVED, CANCELLED). */
public enum OrderStatus {
    DRAFT, CONFIRMED, CANCELLED, RECEIVED
}
