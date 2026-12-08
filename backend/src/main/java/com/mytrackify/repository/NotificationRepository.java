package com.mytrackify.repository;

import com.mytrackify.entity.Notification;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @Query("SELECT n FROM Notification n WHERE n.recipientGroup IN :groups OR n.recipientStudentId = :studentId " +
           "ORDER BY n.createdAt DESC")
    List<Notification> findForStudent(Collection<String> groups, Long studentId, Pageable pageable);

    List<Notification> findByRecipientStudentId(Long studentId);

    long deleteByRecipientStudentId(Long studentId);
}
