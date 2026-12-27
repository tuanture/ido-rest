package ru.ido.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "education_orders")
public class EducationOrder extends BaseEntity {
    @Column(name = "number", nullable = false)
    private String number;

    @Column(name = "issued_on", nullable = false)
    private LocalDate issuedOn;

    @ManyToOne(optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private StudyGroup group;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false)
    private OrderKind kind;

    @Column(name = "reason")
    private String reason;

    @Column(name = "posted", nullable = false)
    private boolean posted;

    public String getNumber() { return number; }
    public void setNumber(String number) { this.number = number; }

    public LocalDate getIssuedOn() { return issuedOn; }
    public void setIssuedOn(LocalDate issuedOn) { this.issuedOn = issuedOn; }

    public StudyGroup getGroup() { return group; }
    public void setGroup(StudyGroup group) { this.group = group; }

    public OrderKind getKind() { return kind; }
    public void setKind(OrderKind kind) { this.kind = kind; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public boolean isPosted() { return posted; }
    public void setPosted(boolean posted) { this.posted = posted; }
}
