package cn.campus;

import cn.campus.Models.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CampusController {
    private final CampusService service;

    public CampusController(CampusService service) {
        this.service = service;
    }

    @PostMapping("/students")
    @ResponseStatus(HttpStatus.CREATED)
    public Student createStudent(@Valid @RequestBody StudentInput input) {
        return service.createStudent(input);
    }

    @GetMapping("/students")
    public Results<Student> students(@RequestParam(defaultValue = "1") @Min(1) int page,
                                     @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.students(page, size);
    }

    @GetMapping("/activities")
    public Results<Activity> list(@RequestParam(defaultValue = "") @Size(max = 80) String keyword,
                                  @RequestParam(defaultValue = "") @Size(max = 24) String category,
                                  @RequestParam(required = false) Status status,
                                  @RequestParam(defaultValue = "1") @Min(1) int page,
                                  @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.search(keyword, category, status, page, size);
    }

    @PostMapping("/activities")
    @ResponseStatus(HttpStatus.CREATED)
    public Activity create(@RequestBody @Valid ActivityInput input) {
        return service.create(input);
    }

    @GetMapping("/activities/{id}")
    public Activity detail(@PathVariable @Positive long id) {
        return service.get(id);
    }

    @PutMapping("/activities/{id}")
    public Activity update(@PathVariable @Positive long id, @RequestBody @Valid ActivityInput input) {
        return service.edit(id, input);
    }

    @DeleteMapping("/activities/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable @Positive long id) {
        service.delete(id);
    }

    @PostMapping("/activities/{id}/registrations")
    @ResponseStatus(HttpStatus.CREATED)
    public Registration register(@PathVariable @Positive long id, @RequestBody @Valid Signup input) {
        return service.register(id, input.studentId());
    }

    @DeleteMapping("/activities/{id}/registrations/{studentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable @Positive long id, @PathVariable @Positive long studentId) {
        service.cancel(id, studentId);
    }

    @GetMapping("/activities/{id}/registrations")
    public Results<Member> members(@PathVariable @Positive long id,
                                   @RequestParam(defaultValue = "1") @Min(1) int page,
                                   @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.members(id, page, size);
    }

    @GetMapping("/activities/{id}/stats")
    public Stats stats(@PathVariable @Positive long id) {
        return service.statistics(id);
    }
}
