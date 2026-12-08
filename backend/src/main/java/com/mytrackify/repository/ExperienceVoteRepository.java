package com.mytrackify.repository;

import com.mytrackify.entity.ExperienceVote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ExperienceVoteRepository extends JpaRepository<ExperienceVote, Long> {

    boolean existsByStudentIdAndExperienceId(Long studentId, Long experienceId);

    long deleteByStudentIdAndExperienceId(Long studentId, Long experienceId);

    @Query("SELECT v.experienceId FROM ExperienceVote v WHERE v.studentId = :studentId AND v.experienceId IN :experienceIds")
    List<Long> findVotedIds(Long studentId, Collection<Long> experienceIds);

    List<ExperienceVote> findByStudentId(Long studentId);

    long deleteByStudentId(Long studentId);

    long deleteByExperienceIdIn(Collection<Long> experienceIds);
}
