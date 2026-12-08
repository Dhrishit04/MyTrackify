package com.mytrackify.search;

import com.mytrackify.entity.Company;
import com.mytrackify.entity.InterviewExperience;
import com.mytrackify.entity.RoundAttempt;

import java.util.Arrays;
import java.util.List;

/** The searchable fields of one experience, as stored in Elasticsearch and matched by the database engine. */
public record SearchDoc(Long id, Long companyId, String companyName, String sector, Integer roundNumber,
                        String roundType, String outcome, Integer difficulty, List<String> topics,
                        String questions, String tips, String createdAt) {

    static SearchDoc of(InterviewExperience e) {
        RoundAttempt a = e.getAttempt();
        Company c = a.getJourney().getProcess().getCompany();
        List<String> topics = e.getTopics() == null ? List.of()
                : Arrays.stream(e.getTopics().split(",")).map(String::trim).filter(t -> !t.isEmpty()).toList();
        return new SearchDoc(e.getId(), c.getId(), c.getName(), c.getSector(), a.getRoundNumber(), a.getRoundType(),
                a.getOutcome(), e.getDifficultyRating(), topics, e.getQuestionsAsked(), e.getPreparationTips(),
                e.getCreatedAt() == null ? null : e.getCreatedAt().toString());
    }

    static boolean visible(InterviewExperience e) {
        return !Boolean.TRUE.equals(e.getFlagged()) && e.getMergedIntoId() == null;
    }
}
