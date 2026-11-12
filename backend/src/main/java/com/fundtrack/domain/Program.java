package com.fundtrack.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "program")
public class Program {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "fiscal_year", nullable = false)
    private int fiscalYear;

    @Column(name = "allocated_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal allocatedAmount;

    protected Program() {
    }

    public Program(String code, String name, int fiscalYear, BigDecimal allocatedAmount) {
        this.code = code;
        this.name = name;
        this.fiscalYear = fiscalYear;
        this.allocatedAmount = allocatedAmount;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public int getFiscalYear() { return fiscalYear; }
    public BigDecimal getAllocatedAmount() { return allocatedAmount; }
}
