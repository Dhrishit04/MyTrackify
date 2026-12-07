package com.mytrackify.repository;

import java.util.Optional;

import com.mytrackify.entity.InterviewProcess;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface InterviewProcessRepository extends JpaRepository<InterviewProcess, Long> {
    Optional<InterviewProcess> findFirstByCompany_IdAndIsCurrentTrueOrderByCreatedAtDesc(Long companyId);
}
