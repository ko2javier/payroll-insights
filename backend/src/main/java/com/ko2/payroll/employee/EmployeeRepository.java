package com.ko2.payroll.employee;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EmployeeRepository extends JpaRepository<Employee, Integer> {

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Integer id);

    // A null filter matches everyone. The count query is explicit because a fetch join can't be counted.
    // The cast tells PostgreSQL the type of a null search; without it the parameter arrives as bytea.
    // full_name has the ci_ai collation (V3), so LIKE already ignores case and accents.
    @Query(value = """
            select e from Employee e join fetch e.country c
            where (cast(:search as String) is null or e.fullName like concat('%', cast(:search as String), '%'))
              and (:country is null or c.code = :country)
              and (:department is null or e.department = :department)
              and (:jobTitle is null or e.jobTitle = :jobTitle)
            """,
            countQuery = """
            select count(e) from Employee e join e.country c
            where (cast(:search as String) is null or e.fullName like concat('%', cast(:search as String), '%'))
              and (:country is null or c.code = :country)
              and (:department is null or e.department = :department)
              and (:jobTitle is null or e.jobTitle = :jobTitle)
            """)
    Page<Employee> search(String search, String country, String department, JobTitle jobTitle, Pageable pageable);
}
