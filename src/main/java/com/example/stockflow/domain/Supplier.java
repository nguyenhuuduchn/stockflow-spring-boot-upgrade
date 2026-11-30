package com.example.stockflow.domain;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Table;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "supplier")
public class Supplier extends BaseEntity {

    @Column(nullable = false)
    private String name;

    private String email;

    @Column(name = "lead_time_days", nullable = false)
    private int leadTimeDays;
}
