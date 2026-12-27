package ru.ido.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "order_items")
public class OrderItem extends BaseEntity {
    @ManyToOne(optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private EducationOrder order;

    @ManyToOne(optional = false)
    @JoinColumn(name = "enrollment_id", nullable = false)
    private Enrollment enrollment;

    @ManyToOne(optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private StudyGroup group;

    @Column(name = "leave_start")
    private LocalDate leaveStart;

    @Column(name = "leave_end")
    private LocalDate leaveEnd;

    @Column(name = "return_date")
    private LocalDate returnDate;

    public EducationOrder getOrder() { return order; }
    public void setOrder(EducationOrder order) { this.order = order; }

    public Enrollment getEnrollment() { return enrollment; }
    public void setEnrollment(Enrollment enrollment) { this.enrollment = enrollment; }

    public StudyGroup getGroup() { return group; }
    public void setGroup(StudyGroup group) { this.group = group; }

    public LocalDate getLeaveStart() { return leaveStart; }
    public void setLeaveStart(LocalDate leaveStart) { this.leaveStart = leaveStart; }

    public LocalDate getLeaveEnd() { return leaveEnd; }
    public void setLeaveEnd(LocalDate leaveEnd) { this.leaveEnd = leaveEnd; }

    public LocalDate getReturnDate() { return returnDate; }
    public void setReturnDate(LocalDate returnDate) { this.returnDate = returnDate; }
}
