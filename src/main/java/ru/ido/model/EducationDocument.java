package ru.ido.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "education_documents")
public class EducationDocument extends BaseEntity {
    @OneToOne(optional = false)
    @JoinColumn(name = "order_item_id", nullable = false, unique = true)
    private OrderItem orderItem;

    @Column(name = "kind", nullable = false)
    private String kind;

    @Column(name = "series")
    private String series;

    @Column(name = "number", nullable = false)
    private String number;

    @Column(name = "registration_number", nullable = false)
    private String registrationNumber;

    @Column(name = "issued_on", nullable = false)
    private LocalDate issuedOn;

    public OrderItem getOrderItem() { return orderItem; }
    public void setOrderItem(OrderItem orderItem) { this.orderItem = orderItem; }

    public String getKind() { return kind; }
    public void setKind(String kind) { this.kind = kind; }

    public String getSeries() { return series; }
    public void setSeries(String series) { this.series = series; }

    public String getNumber() { return number; }
    public void setNumber(String number) { this.number = number; }

    public String getRegistrationNumber() { return registrationNumber; }
    public void setRegistrationNumber(String registrationNumber) { this.registrationNumber = registrationNumber; }

    public LocalDate getIssuedOn() { return issuedOn; }
    public void setIssuedOn(LocalDate issuedOn) { this.issuedOn = issuedOn; }
}
