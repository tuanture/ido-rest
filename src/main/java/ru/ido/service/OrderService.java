package ru.ido.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.*;
import ru.ido.model.*;
import static ru.ido.service.BusinessException.require;
import static ru.ido.model.EnrollmentStatus.*;
import static jakarta.persistence.LockModeType.PESSIMISTIC_WRITE;

@Service
@Transactional
public class OrderService {
    @PersistenceContext
    private EntityManager em;

    private final DataService data;

    public OrderService(DataService data) {
        this.data = data;
    }

    public EducationOrder post(Long id) {
        EducationOrder order = id == null ? null : em.find(EducationOrder.class, id, PESSIMISTIC_WRITE);
        if (order == null) throw new RecordNotFoundException();
        require(!order.isPosted(), "Приказ уже проведён.");
        StudyGroup group = order.getGroup();
        em.lock(group, PESSIMISTIC_WRITE);
        long capacity = em.createQuery("select g.capacity from StudyGroup g where g.id = :id",
                Integer.class).setParameter("id", group.getId()).getSingleResult();
        var items = em.createQuery("select i from OrderItem i where i.order = :o order by i.id",
                OrderItem.class).setParameter("o", order).getResultList();
        require(!items.isEmpty(), "Добавьте хотя бы одного слушателя.");
        if (order.getKind() == OrderKind.ADMIT) {
            require(data.occupied(group) + items.size() <= capacity,
                    "В группе недостаточно мест для всего приказа.");
        }
        for (OrderItem item : items) {
            Enrollment e = item.getEnrollment();
            em.refresh(e, PESSIMISTIC_WRITE);
            require(group.getId().equals(e.getGroup().getId()), "Группы не совпадают.");
            apply(order, item, e);
        }
        order.setPosted(true);
        em.flush();
        return order;
    }

    private void apply(EducationOrder order, OrderItem item, Enrollment e) {
        var status = e.getStatus();
        String name = e.getStudent().getFullName() + " — ";
        switch (order.getKind()) {
            case ADMIT -> {
                require(status == PENDING, name + "запись не ожидает зачисления.");
                e.setStatus(ACTIVE);
            }
            case EXPEL -> {
                require(status == ACTIVE || status == ON_LEAVE, name + "нельзя отчислить.");
                e.setStatus(EXPELLED);
            }
            case LEAVE -> {
                require(status == ACTIVE, name + "отпуск доступен только обучающимся.");
                require(item.getLeaveStart() != null && item.getLeaveEnd() != null
                        && !item.getLeaveEnd().isBefore(item.getLeaveStart()), name + "проверьте даты отпуска.");
                e.setStatus(ON_LEAVE);
            }
            case RETURN -> {
                require(status == ON_LEAVE, name + "нет действующего отпуска.");
                var start = em.createQuery("""
                    select max(i.leaveStart) from OrderItem i where i.enrollment = :e
                    and i.order.posted = true and i.order.kind = :kind
                    """, java.time.LocalDate.class).setParameter("e", e)
                    .setParameter("kind", OrderKind.LEAVE).getSingleResult();
                require(start != null && item.getReturnDate() != null && !item.getReturnDate().isBefore(start),
                        name + "проверьте дату выхода.");
                e.setStatus(ACTIVE);
            }
            case ISSUE -> {
                long count = em.createQuery("select count(d) from EducationDocument d where d.orderItem = :i",
                        Long.class).setParameter("i", item).getSingleResult();
                require(count == 1, name + "заполните реквизиты документа.");
            }
        }
    }
}
