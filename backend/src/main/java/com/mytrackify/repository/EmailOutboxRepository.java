package com.mytrackify.repository;

import com.mytrackify.entity.EmailOutbox;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.QueryHints;

import java.util.List;

public interface EmailOutboxRepository extends JpaRepository<EmailOutbox, Long> {

    /** Oldest first, FOR UPDATE SKIP LOCKED (-2), so several backend replicas never publish the same row at once. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    List<EmailOutbox> findTop100ByOrderByIdAsc();

    long deleteByRecipient(String recipient);
}
