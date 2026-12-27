package com.Krikbuzz.main.match.match;

import com.Krikbuzz.main.prediction.PredictionService;
import com.Krikbuzz.main.websocket.BallWebSocketPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MatchSimulatorServicePredictionTest {

    @Mock
    private MatchRepository matchRepository;

    @Mock
    private BallRepository ballRepository;

    @Mock
    private BallWebSocketPublisher ballWebSocketPublisher;

    @Mock
    private PredictionService predictionService;

    @InjectMocks
    private MatchSimulatorService simulatorService;

    @Test
    void simulateNextBall_voidsPendingPredictionsWhenInningsOneEndsAllOut() {
        Match match = liveMatch(10L, 1);

        List<Ball> tenWickets = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            Ball b = new Ball();
            b.setInnings(1);
            b.setOverNumber(1 + (i - 1) / 6);
            b.setLegalBall(true);
            b.setTotalRuns(0);
            b.setWicket(true);
            tenWickets.add(b);
        }

        when(matchRepository.findById(10L)).thenReturn(Optional.of(match));
        when(ballRepository.findByMatch_IdOrderBySeqAsc(10L)).thenReturn(tenWickets);

        simulatorService.startSimulation(10L);
        simulatorService.simulateNextBall();

        verify(predictionService).voidPendingPredictionsForInnings(10L, 1);
        assertEquals(2, match.getInnings());
        assertEquals(0, match.getLegalBalls());
        assertEquals(0, match.getWickets());
    }

    @Test
    void simulateNextBall_voidsPendingPredictionsWhenInningsTwoEnds() {
        Match match = liveMatch(11L, 2);

        List<Ball> inningsTwoBalls = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            Ball b = new Ball();
            b.setInnings(2);
            b.setOverNumber(1 + (i - 1) / 6);
            b.setLegalBall(true);
            b.setTotalRuns(0);
            b.setWicket(true);
            inningsTwoBalls.add(b);
        }

        when(matchRepository.findById(11L)).thenReturn(Optional.of(match));
        when(ballRepository.findByMatch_IdOrderBySeqAsc(11L)).thenReturn(inningsTwoBalls);

        simulatorService.startSimulation(11L);
        simulatorService.simulateNextBall();

        verify(predictionService).voidPendingPredictionsForInnings(11L, 2);
        assertEquals("COMPLETED", match.getStatus());
        assertNull(simulatorService.getActiveMatchId());
    }

    private Match liveMatch(Long id, int innings) {
        Match match = new Match();
        ReflectionTestUtils.setField(match, "id", id);
        match.setStatus("LIVE");
        match.setInnings(innings);
        match.setLegalBalls(0);
        match.setTotalRuns(0);
        match.setWickets(0);
        return match;
    }
}
