package ru.ido.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "programs")
public class Program extends BaseEntity {
    @Column(name = "title", nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false)
    private ProgramKind kind;

    @Column(name = "hours", nullable = false)
    private int hours;

    @Column(name = "price", nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public ProgramKind getKind() { return kind; }
    public void setKind(ProgramKind kind) { this.kind = kind; }

    public int getHours() { return hours; }
    public void setHours(int hours) { this.hours = hours; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
}
