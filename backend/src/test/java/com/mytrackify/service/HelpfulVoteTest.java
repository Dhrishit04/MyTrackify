package com.mytrackify.service;

import com.mytrackify.entity.InterviewExperience;
import com.mytrackify.repository.ExperienceVoteRepository;
import com.mytrackify.repository.InterviewExperienceRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class HelpfulVoteTest {

    private final InterviewExperienceRepository experiences = mock(InterviewExperienceRepository.class);
    private final ExperienceVoteRepository votes = mock(ExperienceVoteRepository.class);
    private final InterviewService service = new InterviewService(null, null, null, experiences, null, null, null, votes, null);

    @Test
    void aStudentCountsOnceAndCanTakeTheVoteBack() {
        InterviewExperience e = InterviewExperience.builder().id(7L).helpfulCount(4).build();
        when(experiences.findById(7L)).thenReturn(Optional.of(e));

        when(votes.existsByStudentIdAndExperienceId(1L, 7L)).thenReturn(false, true);
        assertEquals(5, service.markHelpful(1L, 7L));
        assertEquals(5, service.markHelpful(1L, 7L), "second vote is a no-op");
        verify(votes, times(1)).save(any());

        when(votes.deleteByStudentIdAndExperienceId(1L, 7L)).thenReturn(1L, 0L);
        assertEquals(4, service.unmarkHelpful(1L, 7L));
        assertEquals(4, service.unmarkHelpful(1L, 7L), "removing a vote that isn't there changes nothing");
    }
}
