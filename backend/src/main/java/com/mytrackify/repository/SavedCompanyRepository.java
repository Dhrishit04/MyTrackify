package com.mytrackify.repository;

import com.mytrackify.entity.SavedCompany;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SavedCompanyRepository extends JpaRepository<SavedCompany, Long> {
    List<SavedCompany> findByStudentId(Long studentId);
    List<SavedCompany> findByCompanyId(Long companyId);
    boolean existsByStudentIdAndCompanyId(Long studentId, Long companyId);
    long deleteByStudentIdAndCompanyId(Long studentId, Long companyId);

    long deleteByStudentId(Long studentId);
}
