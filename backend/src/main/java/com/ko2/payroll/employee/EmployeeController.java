package com.ko2.payroll.employee;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/employees")
class EmployeeController {

    private final EmployeeService service;

    EmployeeController(EmployeeService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("hasRole('HR_MANAGER')")
    ResponseEntity<EmployeeResponse> create(@Valid @RequestBody EmployeeRequest request, Principal user) {
        EmployeeResponse created = service.create(request, user.getName());
        return ResponseEntity.created(URI.create("/api/employees/" + created.id())).body(created);
    }

    @GetMapping
    EmployeePage list(@RequestParam(required = false) String search,
                      @RequestParam(required = false) String country,
                      @RequestParam(required = false) String department,
                      @RequestParam(required = false) String jobTitle,
                      @RequestParam(defaultValue = "desc") String sort,
                      @RequestParam(defaultValue = "0") int page,
                      @RequestParam(defaultValue = "20") int size) {
        return service.list(search, country, department, jobTitle, sort, page, size);
    }

    @GetMapping("/{id}")
    EmployeeResponse find(@PathVariable int id) {
        return service.find(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('HR_MANAGER')")
    EmployeeResponse update(@PathVariable int id, @Valid @RequestBody EmployeeRequest request, Principal user) {
        return service.update(id, request, user.getName());
    }

    @GetMapping("/{id}/salary-history")
    List<SalaryChange> salaryHistory(@PathVariable int id) {
        return service.salaryHistory(id);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('HR_MANAGER')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable int id) {
        service.delete(id);
    }
}
