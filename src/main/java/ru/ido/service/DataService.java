package ru.ido.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.transaction.annotation.Isolation;
import ru.ido.model.*;
import static ru.ido.service.BusinessException.require;
import static ru.ido.model.EnrollmentStatus.*;

@Service
@Transactional
public class DataService {
    @PersistenceContext
    private EntityManager em;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, List<? extends BaseEntity>> snapshot(Map<String, Class<? extends BaseEntity>> types) {
        Map<String, List<? extends BaseEntity>> records = new LinkedHashMap<>();
        types.forEach((name, type) -> records.put(name, list(type)));
        return records;
    }

    @Transactional(readOnly = true)
    public <T extends BaseEntity> List<T> list(Class<T> type) {
        return em.createQuery("select x from " + em.getMetamodel().entity(type).getName()
                + " x order by x.id", type).getResultList();
    }

    @Transactional(readOnly = true)
    public <T extends BaseEntity> T find(Class<T> type, Long id) {
        return load(type, id, LockModeType.NONE);
    }

    private <T> T load(Class<T> type, Long id, LockModeType lock) {
        T row = id == null ? null : em.find(type, id, lock);
        if (row == null) throw new RecordNotFoundException();
        return row;
    }

    private <T extends BaseEntity> T ref(Class<T> type, T value) {
        require(value != null && value.getId() != null, "Укажите id связанной записи.");
        return load(type, value.getId(), LockModeType.PESSIMISTIC_WRITE);
    }

    private String text(String value) {
        require(value != null && !value.isBlank(), "Заполните обязательные поля.");
        return value.strip();
    }

    private void draft(EducationOrder order) {
        require(!order.isPosted(), "Проведённый приказ нельзя изменить.");
    }

    private void editable(BaseEntity row) {
        if (row instanceof EducationOrder o) draft(o);
        if (row instanceof OrderItem i) draft(ref(EducationOrder.class, i.getOrder()));
        if (row instanceof EducationDocument d) draft(ref(EducationOrder.class, d.getOrderItem().getOrder()));
        if (row instanceof Enrollment e) require(e.getStatus() == PENDING,
                "После зачисления статус меняется только приказом.");
    }

    private void flush() {
        try {
            em.flush();
        } catch (PersistenceException ex) {
            throw new BusinessException("Проверьте уникальность значений и связи с другими записями.");
        }
    }

    public <T extends BaseEntity> void delete(Class<T> type, Long id) {
        T row = load(type, id, LockModeType.PESSIMISTIC_WRITE);
        editable(row);
        if (row instanceof Program program) {
            long groups = em.createQuery("select count(g) from StudyGroup g where g.program = :program",
                    Long.class).setParameter("program", program).getSingleResult();
            require(groups == 0, "Программа используется в учебных группах. Сначала измените или удалите их.");
        }
        em.remove(row);
        flush();
    }

    public <T extends BaseEntity> T save(T input) {
        require(input != null, "Нет данных для сохранения.");
        if (em.contains(input)) em.detach(input);
        BaseEntity old = input.getId() == null ? null :
                load(input.getClass(), input.getId(), LockModeType.PESSIMISTIC_WRITE);
        if (old != null) editable(old);

        switch (input) {
            case Program p -> {
                p.setTitle(text(p.getTitle()));
                require(p.getKind() != null && p.getHours() > 0, "Укажите вид программы и часы.");
                require(p.getPrice() != null && p.getPrice().signum() >= 0, "Проверьте стоимость.");
            }
            case Student s -> {
                s.setFullName(text(s.getFullName()));
                require(s.getBirthDate() != null, "Введите дату рождения.");
            }
            case StudyGroup g -> {
                g.setCode(text(g.getCode()));
                g.setProgram(ref(Program.class, g.getProgram()));
                require(g.getStartDate() != null && g.getEndDate() != null
                        && g.getEndDate().isAfter(g.getStartDate()), "Проверьте даты занятий.");
                require(g.getCapacity() > 0 && (old == null || g.getCapacity() >= occupied(g)),
                        "Вместимость должна быть положительной и учитывать занятые места.");
            }
            case Enrollment e -> {
                e.setGroup(ref(StudyGroup.class, e.getGroup()));
                e.setStudent(ref(Student.class, e.getStudent()));
                e.setStatus(PENDING);
                require(e.getEnrolledOn() != null, "Введите дату записи.");
                Long count = em.createQuery("""
                    select count(e) from Enrollment e where e.student = :s and e.group = :g
                    and e.id <> :id""", Long.class).setParameter("s", e.getStudent())
                    .setParameter("g", e.getGroup()).setParameter("id", old == null ? -1L : e.getId())
                    .getSingleResult();
                require(count == 0, "Слушатель уже записан в эту группу.");
            }
            case Contract c -> {
                c.setNumber(text(c.getNumber()));
                c.setPayerName(text(c.getPayerName()));
                c.setEnrollment(ref(Enrollment.class, c.getEnrollment()));
                require(c.getSignedOn() != null && c.getAmount() != null && c.getAmount().signum() >= 0,
                        "Проверьте дату и сумму договора.");
            }
            case EducationOrder o -> {
                o.setNumber(text(o.getNumber()));
                o.setGroup(ref(StudyGroup.class, o.getGroup()));
                require(o.getKind() != null && o.getIssuedOn() != null, "Укажите вид и дату приказа.");
                if (old instanceof EducationOrder prior && (prior.getKind() != o.getKind()
                        || !prior.getGroup().getId().equals(o.getGroup().getId()))) {
                    long lines = em.createQuery("select count(i) from OrderItem i where i.order = :o",
                            Long.class).setParameter("o", prior).getSingleResult();
                    require(lines == 0, "Перед сменой группы или вида приказа удалите его строки.");
                }
                o.setPosted(false);
            }
            case OrderItem i -> {
                var order = ref(EducationOrder.class, i.getOrder());
                draft(order);
                var e = ref(Enrollment.class, i.getEnrollment());
                require(e.getGroup().getId().equals(order.getGroup().getId()), "Группы не совпадают.");
                i.setOrder(order);
                i.setEnrollment(e);
                i.setGroup(order.getGroup());
            }
            case EducationDocument d -> {
                var item = ref(OrderItem.class, d.getOrderItem());
                var order = ref(EducationOrder.class, item.getOrder());
                draft(order);
                require(order.getKind() == OrderKind.ISSUE, "Выберите приказ о выдаче.");
                d.setOrderItem(item);
                d.setNumber(text(d.getNumber()));
                d.setKind(text(d.getKind()));
                d.setRegistrationNumber(text(d.getRegistrationNumber()));
                require(d.getIssuedOn() != null, "Укажите дату выдачи.");
            }
            default -> throw new BusinessException("Неизвестный тип записи.");
        }
        try {
            T result = em.merge(input);
            em.flush();
            return result;
        } catch (PersistenceException ex) {
            throw new BusinessException("Не удалось сохранить запись. Проверьте уникальность и связи.");
        }
    }

    public long occupied(StudyGroup group) {
        return em.createQuery("""
            select count(e) from Enrollment e where e.group = :g
            and (e.status = :active or e.status = :leaveStatus)
            """, Long.class).setParameter("g", group)
            .setParameter("active", ACTIVE).setParameter("leaveStatus", ON_LEAVE)
            .getSingleResult();
    }
}
