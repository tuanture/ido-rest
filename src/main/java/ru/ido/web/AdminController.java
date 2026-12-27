package ru.ido.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import ru.ido.model.*;
import ru.ido.service.BusinessException;
import ru.ido.service.DataService;
import ru.ido.service.OrderService;

import java.util.List;
import java.util.Map;

@Controller
public class AdminController {
    private static final Map<String, Class<? extends BaseEntity>> TYPES = Map.of(
            "program", Program.class, "group", StudyGroup.class, "student", Student.class,
            "enrollment", Enrollment.class, "contract", Contract.class, "order", EducationOrder.class,
            "item", OrderItem.class, "document", EducationDocument.class);

    private final DataService data;
    private final OrderService orders;
    private final ObjectMapper json;

    public AdminController(DataService data, OrderService orders, ObjectMapper json) {
        this.data = data;
        this.orders = orders;
        this.json = json;
    }

    private Class<? extends BaseEntity> type(String section) {
        var type = TYPES.get(section);
        if (type == null) throw new BusinessException("Неизвестный раздел.");
        return type;
    }

    @GetMapping("/")
    public String index(Model model) throws JsonProcessingException {
        var records = data.snapshot(TYPES);
        model.addAttribute("snapshot", json.writeValueAsString(records));
        model.addAttribute("programs", records.get("program"));
        return "index";
    }

    public record Result(Long savedId, Map<String, List<? extends BaseEntity>> records) {}

    @PostMapping("/records/{section}")
    @ResponseBody
    public Result save(@PathVariable String section, @RequestBody JsonNode input) throws JsonProcessingException {
        BaseEntity row = json.treeToValue(input, type(section));
        Long id = data.save(row).getId();
        return new Result(id, data.snapshot(TYPES));
    }

    @DeleteMapping("/records/{section}/{id}")
    @ResponseBody
    public Result delete(@PathVariable String section, @PathVariable Long id) {
        data.delete(type(section), id);
        return new Result(null, data.snapshot(TYPES));
    }

    @PostMapping("/orders/{id}/post")
    @ResponseBody
    public Result post(@PathVariable Long id) {
        orders.post(id);
        return new Result(id, data.snapshot(TYPES));
    }

    @ExceptionHandler(BusinessException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    @ResponseBody
    public Map<String, String> conflict(BusinessException error) {
        return Map.of("error", error.getMessage());
    }

    @ExceptionHandler({JsonProcessingException.class, HttpMessageNotReadableException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ResponseBody
    public Map<String, String> invalidInput() {
        return Map.of("error", "Проверьте значения полей, числа и даты.");
    }
}
