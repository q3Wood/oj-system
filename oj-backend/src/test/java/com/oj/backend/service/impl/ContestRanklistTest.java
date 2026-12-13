package com.oj.backend.service.impl;

import com.oj.backend.common.JudgeConstants;
import com.oj.backend.entity.Contest;
import com.oj.backend.entity.ContestProblem;
import com.oj.backend.entity.Submission;
import com.oj.backend.entity.User;
import com.oj.backend.mapper.*;
import com.oj.backend.vo.ContestRankVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContestRanklistTest {

    @Mock
    private ContestMapper contestMapper;
    @Mock
    private ContestProblemMapper contestProblemMapper;
    @Mock
    private ProblemMapper problemMapper;
    @Mock
    private SubmissionMapper submissionMapper;
    @Mock
    private UserMapper userMapper;
    @Mock
    private PostMapper postMapper;
    @Mock
    private ContestUserMapper contestUserMapper;

    @InjectMocks
    private ContestServiceImpl contestService;

    @Test
    void ranklistTracksAndSortsBySeconds() {
        LocalDateTime start = LocalDateTime.of(2026, 12, 13, 14, 0, 0);
        Contest contest = new Contest();
        contest.setId(1L);
        contest.setStartTime(start);
        contest.setEndTime(start.plusHours(2));

        ContestProblem cpA = new ContestProblem();
        cpA.setContestId(1L);
        cpA.setProblemId(100L);
        cpA.setDisplayId("A");

        // User 1: 1 CE (ignored), 1 WA (+1200s), AC at +65s => total 1265s
        Submission s1 = sub(1L, 1L, 100L, JudgeConstants.COMPILE_ERROR, start.plusSeconds(10));
        Submission s2 = sub(2L, 1L, 100L, JudgeConstants.WRONG_ANSWER, start.plusSeconds(30));
        Submission s3 = sub(3L, 1L, 100L, JudgeConstants.ACCEPTED, start.plusSeconds(65));

        // User 2: AC at +45s (same minute 0 as User 3, slower by 30s)
        Submission s4 = sub(4L, 2L, 100L, JudgeConstants.ACCEPTED, start.plusSeconds(45));

        // User 3: AC at +15s (same minute 0 as User 2, faster by 30s)
        Submission s5 = sub(5L, 3L, 100L, JudgeConstants.ACCEPTED, start.plusSeconds(15));

        when(contestMapper.selectById(1L)).thenReturn(contest);
        when(contestProblemMapper.selectList(any())).thenReturn(List.of(cpA));
        when(submissionMapper.selectList(any())).thenReturn(List.of(s1, s2, s3, s4, s5));
        when(userMapper.selectBatchIds(anyCollection())).thenReturn(List.of(
                user(1L, "alice"),
                user(2L, "bob"),
                user(3L, "carol")
        ));

        List<ContestRankVO> ranklist = contestService.getContestRanklist(1L);
        assertEquals(3, ranklist.size());

        ContestRankVO first = ranklist.get(0);
        assertEquals(1, first.getRank());
        assertEquals("carol", first.getUsername());
        assertEquals(15L, first.getTotalPenaltySeconds());
        assertEquals(15L, first.getProblemResults().get("A").getTimeSec());
        assertEquals(0L, first.getProblemResults().get("A").getTimeMin());

        ContestRankVO second = ranklist.get(1);
        assertEquals(2, second.getRank());
        assertEquals("bob", second.getUsername());
        assertEquals(45L, second.getTotalPenaltySeconds());
        assertEquals(45L, second.getProblemResults().get("A").getTimeSec());

        ContestRankVO third = ranklist.get(2);
        assertEquals(3, third.getRank());
        assertEquals("alice", third.getUsername());
        assertEquals(1, third.getProblemResults().get("A").getWrongTries());
        assertEquals(65L, third.getProblemResults().get("A").getTimeSec());
        assertEquals(1L, third.getProblemResults().get("A").getTimeMin());
        assertEquals(1265L, third.getTotalPenaltySeconds());
        assertEquals(21L, third.getTotalPenalty());
    }

    private static Submission sub(Long id, Long userId, Long problemId, String verdict, LocalDateTime createdAt) {
        Submission s = new Submission();
        s.setId(id);
        s.setUserId(userId);
        s.setProblemId(problemId);
        s.setVerdict(verdict);
        s.setCreatedAt(createdAt);
        return s;
    }

    private static User user(Long id, String username) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        return u;
    }
}
