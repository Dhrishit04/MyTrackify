package com.mytrackify.repository;

import java.util.List;

import com.mytrackify.entity.InterviewExperience;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;

@Repository
public interface InterviewExperienceRepository extends JpaRepository<InterviewExperience, Long> {

    @Query("SELECT ie FROM InterviewExperience ie " +
           "JOIN ie.attempt ra " +
           "JOIN ra.journey aj " +
           "JOIN aj.process ip " +
           "WHERE ip.company.id = :companyId " +
           "ORDER BY ie.createdAt DESC")
    Page<InterviewExperience> findByCompanyId(Long companyId, Pageable pageable);

    /** What students see: hides flagged and merged-away duplicates. */
    @Query("SELECT ie FROM InterviewExperience ie " +
           "JOIN ie.attempt ra JOIN ra.journey aj JOIN aj.process ip " +
           "WHERE ip.company.id = :companyId " +
           "AND (ie.flagged IS NULL OR ie.flagged = false) AND ie.mergedIntoId IS NULL " +
           "ORDER BY ie.helpfulCount DESC, ie.createdAt DESC")
    List<InterviewExperience> findVisibleByCompanyId(Long companyId, Pageable pageable);

    /** Everything students may see, for search. ponytail: loads the whole visible set; fine for one campus. */
    @Query("SELECT ie FROM InterviewExperience ie " +
           "JOIN FETCH ie.attempt ra JOIN FETCH ra.journey aj JOIN FETCH aj.process ip JOIN FETCH ip.company " +
           "WHERE (ie.flagged IS NULL OR ie.flagged = false) AND ie.mergedIntoId IS NULL")
    List<InterviewExperience> findAllVisible();

    @Query("SELECT ie FROM InterviewExperience ie " +
           "JOIN FETCH ie.attempt ra JOIN FETCH ra.journey aj JOIN FETCH aj.student JOIN FETCH aj.process ip JOIN FETCH ip.company " +
           "WHERE ie.id IN :ids")
    List<InterviewExperience> findAllWithContextByIdIn(Collection<Long> ids);

    /** New, visible experiences at the given companies by anyone except the student, for the weekly digest. */
    @Query("SELECT ie FROM InterviewExperience ie " +
           "JOIN FETCH ie.attempt ra JOIN FETCH ra.journey aj JOIN FETCH aj.process ip JOIN FETCH ip.company c " +
           "WHERE c.id IN :companyIds AND ie.createdAt >= :since AND aj.student.id <> :studentId " +
           "AND (ie.flagged IS NULL OR ie.flagged = false) AND ie.mergedIntoId IS NULL")
    List<InterviewExperience> findNewForDigest(Collection<Long> companyIds, LocalDateTime since, Long studentId);

    Page<InterviewExperience> findByFlaggedTrue(Pageable pageable);

    long countByVerifiedFalse();
}
