package ru.ido.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlRootElement;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import ru.ido.model.*;
import ru.ido.service.BusinessException;
import ru.ido.service.DataService;
import ru.ido.service.OrderService;
import ru.ido.service.RecordNotFoundException;

import java.net.URI;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping(path = "/api", produces = {"application/json", "application/xml", "text/html"})
public class ApiController {
    private static final Map<String, Class<? extends BaseEntity>> TYPES = Map.of(
            "programs", Program.class, "groups", StudyGroup.class, "students", Student.class,
            "enrollments", Enrollment.class, "contracts", Contract.class, "orders", EducationOrder.class,
            "order-items", OrderItem.class, "documents", EducationDocument.class);

    private final DataService data;
    private final OrderService orders;
    private final ObjectMapper mapper;

    public ApiController(DataService data, OrderService orders, ObjectMapper mapper) {
        this.data = data;
        this.orders = orders;
        this.mapper = mapper;
    }

    @JacksonXmlRootElement(localName = "collection")
    public record Records(String resource,
            @JacksonXmlElementWrapper(useWrapping = false)
            @JacksonXmlProperty(localName = "item") List<? extends BaseEntity> items) {}

    @JacksonXmlRootElement(localName = "error")
    public record ApiError(int status, String message) {}

    private Class<? extends BaseEntity> type(String resource) {
        var type = TYPES.get(resource);
        if (type == null) throw new RecordNotFoundException();
        return type;
    }

    @GetMapping("/{resource}")
    public Records list(@PathVariable String resource) {
        return new Records(resource, data.list(type(resource)));
    }

    @GetMapping("/{resource}/{id}")
    public BaseEntity find(@PathVariable String resource, @PathVariable Long id) {
        return data.find(type(resource), id);
    }

    @PostMapping(path = "/{resource}", consumes = {"application/json", "application/xml"})
    public ResponseEntity<BaseEntity> create(@PathVariable String resource, @RequestBody JsonNode body)
            throws JsonProcessingException {
        var row = read(resource, body, null);
        var saved = data.save(row);
        return ResponseEntity.created(URI.create("/api/" + resource + "/" + saved.getId())).body(saved);
    }

    @PutMapping(path = "/{resource}/{id}", consumes = {"application/json", "application/xml"})
    public BaseEntity replace(@PathVariable String resource, @PathVariable Long id, @RequestBody JsonNode body)
            throws JsonProcessingException {
        return data.save(read(resource, body, id));
    }

    private BaseEntity read(String resource, JsonNode body, Long id) throws JsonProcessingException {
        var type = type(resource);
        if (!body.isObject()) throw new IllegalArgumentException("Ожидается объект.");
        var row = mapper.treeToValue(body, type);
        if (row.getId() != null && !row.getId().equals(id)) {
            throw new IllegalArgumentException(id == null
                    ? "При создании id назначается автоматически." : "id в теле запроса и адресе различаются.");
        }
        row.setId(id);
        return row;
    }

    @DeleteMapping("/{resource}/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String resource, @PathVariable Long id) {
        data.delete(type(resource), id);
    }

    @PostMapping("/orders/{id}/post")
    public EducationOrder post(@PathVariable Long id) {
        return orders.post(id);
    }

    @ExceptionHandler(RecordNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiError missing(RecordNotFoundException ex) {
        return new ApiError(404, ex.getMessage());
    }

    @ExceptionHandler(BusinessException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError conflict(BusinessException ex) {
        return new ApiError(409, ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError badRequest(IllegalArgumentException ex) {
        return new ApiError(400, ex.getMessage());
    }

    @ExceptionHandler({JsonProcessingException.class, HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError invalidData() {
        return new ApiError(400, "Проверьте структуру запроса, имена полей, числа и даты.");
    }
}
