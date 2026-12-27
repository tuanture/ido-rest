package ru.ido;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ru.ido.model.*;
import ru.ido.service.BusinessException;
import ru.ido.service.DataService;
import ru.ido.service.OrderService;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static ru.ido.model.EnrollmentStatus.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:ido_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa", "spring.datasource.password="
})
@AutoConfigureMockMvc
class IdoApplicationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired DataService data;
    @Autowired OrderService orders;

    @Test
    void homeShowsDemoPrograms() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<td>Разработка на Java</td>")));
    }

    private JsonNode save(String section, String body) throws Exception {
        var result = mvc.perform(post("/records/" + section)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(result.getResponse().getContentAsByteArray());
    }

    @Test
    void mvcCreatesUpdatesAndDeletesRelatedRecords() throws Exception {
        long id = save("program", """
                {"title":"Spring MVC","kind":"ADVANCED","hours":24,"price":1500.50}
                """).get("savedId").asLong();
        long group = save("group", """
                {"program":{"id":%d},"code":"MVC-01","capacity":8,
                 "startDate":"2027-01-10","endDate":"2027-02-10"}
                """.formatted(id)).get("savedId").asLong();
        save("program", """
                {"id":%d,"title":"Spring MVC и Hibernate","kind":"ADVANCED","hours":36,"price":1700}
                """.formatted(id));
        assertThat(data.find(StudyGroup.class, group).getProgram().getTitle()).isEqualTo("Spring MVC и Hibernate");

        mvc.perform(delete("/records/program/" + id)).andExpect(status().isConflict());
        mvc.perform(delete("/records/group/" + group)).andExpect(status().isOk());
        mvc.perform(delete("/records/program/" + id)).andExpect(status().isOk());
        assertThatThrownBy(() -> data.find(Program.class, id)).isInstanceOf(BusinessException.class);
    }

    @Test
    void invalidInputAndDuplicateEnrollmentAreRejected() throws Exception {
        mvc.perform(post("/records/program").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title":"Курс","kind":"GENERAL","hours":1.5,"price":20}
                        """)).andExpect(status().isBadRequest());
        mvc.perform(post("/records/enrollment").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"student":{"id":1},"group":{"id":1},"enrolledOn":"2026-09-01"}
                        """)).andExpect(status().isConflict()).andExpect(jsonPath("$.error").isNotEmpty());
        mvc.perform(post("/records/item").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"order":{"id":3},"enrollment":{"id":1}}
                        """)).andExpect(status().isConflict());
        mvc.perform(post("/orders/1/post")).andExpect(status().isConflict());
        mvc.perform(delete("/records/order/1")).andExpect(status().isConflict());
    }

    private EducationOrder draft(OrderKind kind, long group) {
        var order = new EducationOrder();
        order.setGroup(data.find(StudyGroup.class, group));
        order.setKind(kind);
        order.setIssuedOn(LocalDate.of(2027, 1, 15));
        order.setNumber("TEST-" + group + "-" + kind);
        return data.save(order);
    }

    private OrderItem addLine(EducationOrder order, long enrollment, boolean withDates) {
        var line = new OrderItem();
        line.setOrder(order);
        line.setEnrollment(data.find(Enrollment.class, enrollment));
        if (withDates) {
            line.setLeaveStart(order.getIssuedOn());
            line.setLeaveEnd(order.getIssuedOn().plusDays(5));
        }
        if (order.getKind() == OrderKind.RETURN) line.setReturnDate(order.getIssuedOn().plusDays(2));
        return data.save(line);
    }

    @Test
    void admissionCannotExceedCapacity() {
        var group = data.find(StudyGroup.class, 1L);
        group.setCapacity(2);
        data.save(group);
        var enrollment = new Enrollment();
        enrollment.setStudent(data.find(Student.class, 3L));
        enrollment.setGroup(group);
        enrollment.setEnrolledOn(LocalDate.of(2026, 9, 1));
        var pending = data.save(enrollment);
        var admission = draft(OrderKind.ADMIT, 1);
        addLine(admission, pending.getId(), false);
        assertThatThrownBy(() -> orders.post(admission.getId()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("недостаточно мест");
        assertThat(data.find(Enrollment.class, pending.getId()).getStatus()).isEqualTo(PENDING);
        assertThat(data.find(EducationOrder.class, admission.getId()).isPosted()).isFalse();
    }

    @Test
    void invalidSecondLineRollsBackFirstLine() {
        var draft = draft(OrderKind.LEAVE, 1);
        addLine(draft, 1, true);
        addLine(draft, 2, false);
        assertThatThrownBy(() -> orders.post(draft.getId()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("даты отпуска");
        assertThat(data.find(EducationOrder.class, draft.getId()).isPosted()).isFalse();
        assertThat(data.find(Enrollment.class, 1L).getStatus()).isEqualTo(ACTIVE);
        assertThat(data.find(Enrollment.class, 2L).getStatus()).isEqualTo(ACTIVE);
    }

    @Test
    void orderLifecycleAndDocumentIssue() throws Exception {
        for (OrderKind kind : List.of(OrderKind.ADMIT, OrderKind.LEAVE, OrderKind.RETURN,
                OrderKind.ISSUE, OrderKind.EXPEL)) {
            var order = draft(kind, 3);
            var line = addLine(order, 4, kind == OrderKind.LEAVE);
            if (kind == OrderKind.ISSUE) {
                assertThatThrownBy(() -> orders.post(order.getId())).hasMessageContaining("реквизиты");
                save("document", """
                        {"orderItem":{"id":%d},"kind":"Свидетельство","registrationNumber":"Т-001",
                         "number":"0001","issuedOn":"2027-03-15"}
                        """.formatted(line.getId()));
            }
            mvc.perform(post("/orders/" + order.getId() + "/post")).andExpect(status().isOk());
            assertThat(data.find(EducationOrder.class, order.getId()).isPosted()).isTrue();
            EnrollmentStatus expected = switch (kind) {
                case LEAVE -> ON_LEAVE;
                case EXPEL -> EXPELLED;
                default -> ACTIVE;
            };
            assertThat(data.find(Enrollment.class, 4L).getStatus()).isEqualTo(expected);
        }
    }
}
