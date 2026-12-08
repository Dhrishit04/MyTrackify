package com.mytrackify.event;

import java.util.Collection;
import java.util.Set;

/**
 * Published inside transactions; listeners run after commit (live push, email, search index),
 * so they never see rolled-back data and never slow the request down.
 */
public final class DomainEvents {

    private DomainEvents() {}

    /** In-app notifications were stored for these students and/or groups (ALL, BATCH_2026). */
    public record NotificationsCreated(Set<Long> studentIds, Set<String> groups) {}

    /** A student logged a journey; savers of the company may want an email. */
    public record ExperienceLogged(Long companyId, String companyName, Long authorId) {}

    /** These experiences were created, hidden, merged or deleted; the search index should follow. */
    public record ExperiencesChanged(Collection<Long> experienceIds) {}
}
