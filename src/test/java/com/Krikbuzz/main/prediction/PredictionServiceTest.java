package com.Krikbuzz.main.prediction;

import com.Krikbuzz.main.match.match.Ball;
import com.Krikbuzz.main.match.match.BallRepository;
import com.Krikbuzz.main.match.match.Match;
import com.Krikbuzz.main.match.match.MatchRepository;
import com.Krikbuzz.main.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PredictionServiceTest {

    @Mock
    private PredictionRepository predictionRepository;

    @Mock
    private BallRepository ballRepository;

    @Mock
    private MatchRepository matchRepository;

    @InjectMocks
    private PredictionService predictionService;

    private User user;
    private Match liveMatch;

    @BeforeEach
    void setUp() {
        user = new User();
        ReflectionTestUtils.setField(user, "id", 1L);
        user.setName("Arjun");
        user.setEmail("arjun@example.com");

        liveMatch = new Match();
        ReflectionTestUtils.setField(liveMatch, "id", 10L);
        liveMatch.setTeamA("India");
        liveMatch.setTeamB("Australia");
        liveMatch.setStatus("LIVE");
        liveMatch.setInnings(1);
        liveMatch.setLegalBalls(6);
        liveMatch.setWickets(1);
    }

    @Test
    void submitPrediction_validBucketsAccepted() {
        when(matchRepository.findById(10L)).thenReturn(Optional.of(liveMatch));
        when(ballRepository.existsByMatch_IdAndInningsAndOverNumber(10L, 1, 2))
                .thenReturn(false);
        when(predictionRepository.existsByMatch_IdAndUser_IdAndInningsAndOverNumber(
                10L, 1L, 1, 2)).thenReturn(false);
        when(predictionRepository.save(any(Prediction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Prediction saved = predictionService.submitPrediction(10L, user, 1, 2, " 6-10 ");

        assertEquals("6-10", saved.getPredictedBucket());
        assertEquals("PENDING", saved.getStatus());
        assertEquals(0, saved.getPoints());
        assertEquals(1, saved.getInnings());
        assertEquals(2, saved.getOverNumber());
    }

    @Test
    void submitPrediction_rejectsNullAndInvalidBuckets() {
        ResponseStatusException nullEx = assertThrows(
                ResponseStatusException.class,
                () -> predictionService.submitPrediction(10L, user, 1, 2, null));
        assertEquals(HttpStatus.BAD_REQUEST, nullEx.getStatusCode());

        ResponseStatusException invalidEx = assertThrows(
                ResponseStatusException.class,
                () -> predictionService.submitPrediction(10L, user, 1, 2, "12-15"));
        assertEquals(HttpStatus.BAD_REQUEST, invalidEx.getStatusCode());
    }

    @Test
    void submitPrediction_rejectsNullUser() {
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> predictionService.submitPrediction(10L, null, 1, 2, "0-5"));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
    }

    @Test
    void submitPrediction_rejectsNonLiveOrMissingMatch() {
        when(matchRepository.findById(99L)).thenReturn(Optional.empty());
        ResponseStatusException notFound = assertThrows(
                ResponseStatusException.class,
                () -> predictionService.submitPrediction(99L, user, 1, 2, "0-5"));
        assertEquals(HttpStatus.NOT_FOUND, notFound.getStatusCode());

        liveMatch.setStatus("COMPLETED");
        when(matchRepository.findById(10L)).thenReturn(Optional.of(liveMatch));
        ResponseStatusException notLive = assertThrows(
                ResponseStatusException.class,
                () -> predictionService.submitPrediction(10L, user, 1, 2, "0-5"));
        assertEquals(HttpStatus.BAD_REQUEST, notLive.getStatusCode());
    }

    @Test
    void submitPrediction_rejectsOutOfRangeInningsOrOver() {
        when(matchRepository.findById(10L)).thenReturn(Optional.of(liveMatch));

        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class,
                        () -> predictionService.submitPrediction(10L, user, 0, 1, "0-5"))
                        .getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class,
                        () -> predictionService.submitPrediction(10L, user, 3, 1, "0-5"))
                        .getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class,
                        () -> predictionService.submitPrediction(10L, user, 1, 21, "0-5"))
                        .getStatusCode());
    }

    @Test
    void submitPrediction_locksPastInningsAndStartedOver() {
        liveMatch.setInnings(2);
        liveMatch.setLegalBalls(6);
        when(matchRepository.findById(10L)).thenReturn(Optional.of(liveMatch));

        ResponseStatusException pastInnings = assertThrows(
                ResponseStatusException.class,
                () -> predictionService.submitPrediction(10L, user, 1, 2, "0-5"));
        assertEquals(HttpStatus.CONFLICT, pastInnings.getStatusCode());

        ResponseStatusException completedOver = assertThrows(
                ResponseStatusException.class,
                () -> predictionService.submitPrediction(10L, user, 2, 1, "0-5"));
        assertEquals(HttpStatus.CONFLICT, completedOver.getStatusCode());

        // Even if legalBalls is still 6, a wide/no-ball means over 2 has already started.
        when(ballRepository.existsByMatch_IdAndInningsAndOverNumber(10L, 2, 2))
                .thenReturn(true);
        ResponseStatusException startedByExtra = assertThrows(
                ResponseStatusException.class,
                () -> predictionService.submitPrediction(10L, user, 2, 2, "6-10"));
        assertEquals(HttpStatus.CONFLICT, startedByExtra.getStatusCode());
    }

    @Test
    void submitPrediction_preventsDuplicateSubmission() {
        when(matchRepository.findById(10L)).thenReturn(Optional.of(liveMatch));
        when(ballRepository.existsByMatch_IdAndInningsAndOverNumber(10L, 1, 2))
                .thenReturn(false);
        when(predictionRepository.existsByMatch_IdAndUser_IdAndInningsAndOverNumber(
                10L, 1L, 1, 2)).thenReturn(true);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> predictionService.submitPrediction(10L, user, 1, 2, "0-5"));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(predictionRepository, never()).save(any());
    }

    @Test
    void submitPrediction_handlesConcurrentUniqueConstraintViolation() {
        when(matchRepository.findById(10L)).thenReturn(Optional.of(liveMatch));
        when(ballRepository.existsByMatch_IdAndInningsAndOverNumber(10L, 1, 2))
                .thenReturn(false);
        when(predictionRepository.existsByMatch_IdAndUser_IdAndInningsAndOverNumber(
                10L, 1L, 1, 2)).thenReturn(false);
        when(predictionRepository.save(any(Prediction.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> predictionService.submitPrediction(10L, user, 1, 2, "11+"));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void settleOver_awardsExactAdjacentAndIncorrectPointsIncludingExtras() {
        // 5 legal balls with 6 runs + 1 wide (1 run) + 1 legal ball (1 run) = 8 runs -> bucket "6-10"
        List<Ball> balls = List.of(
                ball(1, 2, 1, true),
                ball(1, 2, 1, true),
                ball(1, 2, 1, false),
                ball(1, 2, 2, true),
                ball(1, 2, 0, true),
                ball(1, 2, 2, true),
                ball(1, 2, 1, true)
        );

        Prediction exact = prediction("6-10", "PENDING");
        Prediction adjacentLow = prediction("0-5", "PENDING");
        Prediction adjacentHigh = prediction("11+", "PENDING");
        Prediction invalidBucket = prediction("INVALID", "PENDING");

        when(ballRepository.findByMatch_IdAndInningsAndOverNumberOrderBySeqAsc(10L, 1, 2))
                .thenReturn(balls);
        when(predictionRepository.findByMatch_IdAndInningsAndOverNumber(10L, 1, 2))
                .thenReturn(List.of(exact, adjacentLow, adjacentHigh, invalidBucket));

        predictionService.settleOver(10L, 1, 2);

        assertEquals("SETTLED", exact.getStatus());
        assertEquals("6-10", exact.getActualBucket());
        assertEquals(10, exact.getPoints());
        assertNotNull(exact.getSettledAt());

        assertEquals(3, adjacentLow.getPoints());
        assertEquals(3, adjacentHigh.getPoints());
        assertEquals(0, invalidBucket.getPoints());
        verify(predictionRepository).saveAll(anyList());
    }

    @Test
    void settleOver_awardsZeroPointsForNonAdjacentBuckets() {
        // 12 runs -> bucket "11+"
        List<Ball> balls = List.of(
                ball(1, 1, 2, true),
                ball(1, 1, 2, true),
                ball(1, 1, 2, true),
                ball(1, 1, 2, true),
                ball(1, 1, 2, true),
                ball(1, 1, 2, true)
        );

        Prediction wrong = prediction("0-5", "PENDING");
        when(ballRepository.findByMatch_IdAndInningsAndOverNumberOrderBySeqAsc(10L, 1, 1))
                .thenReturn(balls);
        when(predictionRepository.findByMatch_IdAndInningsAndOverNumber(10L, 1, 1))
                .thenReturn(List.of(wrong));

        predictionService.settleOver(10L, 1, 1);

        assertEquals("SETTLED", wrong.getStatus());
        assertEquals("11+", wrong.getActualBucket());
        assertEquals(0, wrong.getPoints());
    }

    @Test
    void settleOver_doesNotSettleBeforeSixLegalDeliveries() {
        // 5 legal balls + 2 extras = 7 deliveries total, but only 5 legal.
        List<Ball> balls = List.of(
                ball(1, 2, 1, true),
                ball(1, 2, 1, true),
                ball(1, 2, 1, false),
                ball(1, 2, 1, false),
                ball(1, 2, 1, true),
                ball(1, 2, 1, true),
                ball(1, 2, 1, true)
        );

        when(ballRepository.findByMatch_IdAndInningsAndOverNumberOrderBySeqAsc(10L, 1, 2))
                .thenReturn(balls);

        predictionService.settleOver(10L, 1, 2);

        verify(predictionRepository, never())
                .findByMatch_IdAndInningsAndOverNumber(any(), any(), any());
        verify(predictionRepository, never()).saveAll(anyList());
    }

    @Test
    void settleOver_preventsDuplicateSettlement() {
        List<Ball> balls = List.of(
                ball(1, 1, 0, true),
                ball(1, 1, 0, true),
                ball(1, 1, 1, true),
                ball(1, 1, 1, true),
                ball(1, 1, 0, true),
                ball(1, 1, 1, true)
        );

        Prediction alreadySettled = prediction("6-10", "SETTLED");
        alreadySettled.setActualBucket("0-5");
        alreadySettled.setPoints(3);

        Prediction alreadyVoid = prediction("11+", "VOID");
        alreadyVoid.setPoints(0);

        when(ballRepository.findByMatch_IdAndInningsAndOverNumberOrderBySeqAsc(10L, 1, 1))
                .thenReturn(balls);
        when(predictionRepository.findByMatch_IdAndInningsAndOverNumber(10L, 1, 1))
                .thenReturn(List.of(alreadySettled, alreadyVoid));

        predictionService.settleOver(10L, 1, 1);

        assertEquals(3, alreadySettled.getPoints());
        assertEquals("SETTLED", alreadySettled.getStatus());
        assertEquals("VOID", alreadyVoid.getStatus());
        verify(predictionRepository, never()).saveAll(anyList());
    }

    @Test
    void voidPendingPredictionsForInnings_voidsPartialAndUnplayedAndSettlesComplete() {
        Prediction completeOver = prediction("0-5", "PENDING");
        completeOver.setOverNumber(10);

        Prediction partialOver = prediction("6-10", "PENDING");
        partialOver.setOverNumber(11);

        Prediction unplayedOver = prediction("11+", "PENDING");
        unplayedOver.setOverNumber(12);

        when(predictionRepository.findByMatch_IdAndInningsAndStatus(10L, 1, "PENDING"))
                .thenReturn(List.of(completeOver, partialOver, unplayedOver));

        when(ballRepository.findByMatch_IdAndInningsAndOverNumberOrderBySeqAsc(10L, 1, 10))
                .thenReturn(List.of(
                        ball(1, 10, 0, true),
                        ball(1, 10, 1, true),
                        ball(1, 10, 1, true),
                        ball(1, 10, 0, true),
                        ball(1, 10, 1, true),
                        ball(1, 10, 1, true)
                ));
        when(ballRepository.findByMatch_IdAndInningsAndOverNumberOrderBySeqAsc(10L, 1, 11))
                .thenReturn(List.of(
                        ball(1, 11, 4, true),
                        ball(1, 11, 2, true)
                ));
        when(ballRepository.findByMatch_IdAndInningsAndOverNumberOrderBySeqAsc(10L, 1, 12))
                .thenReturn(List.of());

        predictionService.voidPendingPredictionsForInnings(10L, 1);

        assertEquals("SETTLED", completeOver.getStatus());
        assertEquals("0-5", completeOver.getActualBucket());
        assertEquals(10, completeOver.getPoints());

        assertEquals("VOID", partialOver.getStatus());
        assertNull(partialOver.getActualBucket());
        assertEquals(0, partialOver.getPoints());
        assertNotNull(partialOver.getSettledAt());

        assertEquals("VOID", unplayedOver.getStatus());
        assertNull(unplayedOver.getActualBucket());
        assertEquals(0, unplayedOver.getPoints());
        assertNotNull(unplayedOver.getSettledAt());
    }

    private Ball ball(int innings, int over, int totalRuns, boolean legal) {
        Ball b = new Ball();
        b.setInnings(innings);
        b.setOverNumber(over);
        b.setTotalRuns(totalRuns);
        b.setLegalBall(legal);
        return b;
    }

    private Prediction prediction(String bucket, String status) {
        Prediction p = new Prediction();
        p.setMatch(liveMatch);
        p.setUser(user);
        p.setInnings(1);
        p.setOverNumber(2);
        p.setPredictedBucket(bucket);
        p.setStatus(status);
        p.setPoints(0);
        return p;
    }
}
