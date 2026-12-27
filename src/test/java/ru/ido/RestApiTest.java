package ru.ido;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.HtmlUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.http.MediaType.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:rest_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa", "spring.datasource.password="
})
@AutoConfigureMockMvc
class RestApiTest {
    private static final String STYLE = "<?xml-stylesheet type=\"text/xsl\" href=\"/ido.xsl\"?>";
    @Autowired MockMvc mvc;

    @ParameterizedTest
    @ValueSource(strings = {"programs", "groups", "students", "enrollments",
            "contracts", "orders", "order-items", "documents"})
    void collectionsAndCards(String resource) throws Exception {
        String list = "/api/" + resource;
        mvc.perform(get(list)).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.resource").value(resource))
                .andExpect(jsonPath("$.items[0].id").value(1));
        mvc.perform(get(list).accept(APPLICATION_XML))
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_XML))
                .andExpect(content().string(startsWith(STYLE)))
                .andExpect(xpath("/collection/item[1]/id").string("1"));
        mvc.perform(get(list + "/1?format=xml"))
                .andExpect(content().string(startsWith(STYLE)))
                .andExpect(xpath("/*/id").string("1"));
        mvc.perform(get(list + "?format=html"))
                .andExpect(content().contentTypeCompatibleWith(TEXT_HTML))
                .andExpect(content().string(containsString(list + "/1?format=html")));
        String html = mvc.perform(get(list + "/1").accept(TEXT_HTML))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(HtmlUtils.htmlUnescape(html)).contains("href=\"" + list + "?format=html\">← К списку");
    }

    @Test
    void mixedFormatCrud() throws Exception {
        var created = mvc.perform(post("/api/students").contentType(APPLICATION_XML).accept(APPLICATION_JSON)
                        .content("""
                                <Student><fullName>Иванов Пётр</fullName><birthDate>2000-04-15</birthDate></Student>
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/students/")))
                .andExpect(jsonPath("$.birthDate").value("2000-04-15")).andReturn();
        String url = created.getResponse().getHeader("Location");
        mvc.perform(get(url).accept(APPLICATION_XML))
                .andExpect(xpath("/Student/fullName").string("Иванов Пётр"));
        mvc.perform(put(url).contentType(APPLICATION_JSON).accept(APPLICATION_XML).content("""
                        {"fullName":"Иванов Пётр Львович","birthDate":"2000-04-15","phone":"123"}
                        """))
                .andExpect(status().isOk()).andExpect(content().string(startsWith(STYLE)))
                .andExpect(xpath("/Student/phone").string("123"));
        mvc.perform(get(url)).andExpect(jsonPath("$.fullName").value("Иванов Пётр Львович"));
        mvc.perform(delete(url)).andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get(url).accept(APPLICATION_XML)).andExpect(status().isNotFound())
                .andExpect(content().string(startsWith(STYLE))).andExpect(xpath("/error/status").string("404"));
    }

    @Test
    void referencesAndXmlUpdate() throws Exception {
        var created = mvc.perform(post("/api/groups").contentType(APPLICATION_JSON).accept(APPLICATION_XML)
                        .content("""
                        {"program":{"id":1},"code":"API-01","capacity":8,"startDate":"2027-01-10","endDate":"2027-02-10"}
                        """))
                .andExpect(status().isCreated()).andExpect(xpath("/StudyGroup/program/id").string("1"))
                .andReturn();
        String url = created.getResponse().getHeader("Location");
        mvc.perform(put(url).contentType(APPLICATION_XML).accept(APPLICATION_JSON).content("""
                        <StudyGroup><program><id>2</id></program><code>API-02</code><capacity>12</capacity>
                        <startDate>2027-01-10</startDate><endDate>2027-02-10</endDate></StudyGroup>
                        """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.program.title").value("Анализ данных"));
        mvc.perform(delete(url)).andExpect(status().isNoContent());
    }

    @Test
    void rejectInvalidRequestsAndProtectStoredData() throws Exception {
        mvc.perform(get("/api/unknown")).andExpect(status().isNotFound());
        mvc.perform(get("/api/programs/1").accept("image/png")).andExpect(status().isNotAcceptable());
        mvc.perform(post("/api/programs").contentType(TEXT_PLAIN).content("abc"))
                .andExpect(status().isUnsupportedMediaType());
        mvc.perform(post("/api/programs").contentType(APPLICATION_XML).content("<Program>"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/programs").contentType(APPLICATION_JSON).content("{\"id\":1}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/programs/1").contentType(APPLICATION_JSON).content("{\"id\":2}"))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/programs/1")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").isNotEmpty());
        mvc.perform(put("/api/programs/9999").contentType(APPLICATION_XML).content("<Program><hours>10</hours></Program>"))
                .andExpect(status().isNotFound());
    }

    @Test
    void postOrderOnce() throws Exception {
        mvc.perform(post("/api/orders/3/post").accept(APPLICATION_XML))
                .andExpect(status().isOk()).andExpect(xpath("/EducationOrder/posted").string("true"));
        mvc.perform(get("/api/enrollments/3")).andExpect(jsonPath("$.status").value("ACTIVE"));
        mvc.perform(post("/api/orders/3/post")).andExpect(status().isConflict());
    }

    @Test
    void stylesheetAndLinks() throws Exception {
        var response = mvc.perform(get("/ido.xsl")).andExpect(status().isOk())
                .andExpect(content().string(containsString("xsl:stylesheet"))).andReturn().getResponse();
        assertThat(response.getContentType()).containsAnyOf("xml", "xsl");
        mvc.perform(get("/api/enrollments/1?format=html"))
                .andExpect(content().string(containsString("/api/students/1?format=html")))
                .andExpect(content().string(containsString("Орлова Анна Игоревна")))
                .andExpect(content().string(containsString("/api/groups/1?format=html")));
    }
}
