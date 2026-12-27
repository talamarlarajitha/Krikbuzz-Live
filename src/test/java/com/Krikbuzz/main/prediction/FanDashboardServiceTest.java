package com.Krikbuzz.main.prediction;

import com.Krikbuzz.main.user.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FanDashboardServiceTest {

    @Mock
    private PredictionRepository predictionRepository;

    @InjectMocks
    private FanDashboardService dashboardService;

    @Test
    void getDashboard_computesStatsRankAndAchievementsUsingOnlySettledPredictions() {
        User alice = user(1L, "Alice");
        User bob = user(2L, "Bob");
        User charlie = user(3L, "Charlie");

        List<Prediction> alicePredictions = List.of(
                prediction(alice, "SETTLED", 10),
                prediction(alice, "SETTLED", 3),
                prediction(alice, "SETTLED", 0),
                prediction(alice, "VOID", 0),
                prediction(alice, "PENDING", 0)
        );

        List<Prediction> allSettled = List.of(
                prediction(bob, "SETTLED", 10),
                prediction(bob, "SETTLED", 10),
                prediction(charlie, "SETTLED", 10),
                prediction(charlie, "SETTLED", 10),
                prediction(alice, "SETTLED", 10),
                prediction(alice, "SETTLED", 3),
                prediction(alice, "SETTLED", 0)
        );

        when(predictionRepository.findByUser_IdOrderByCreatedAtDesc(1L))
                .thenReturn(alicePredictions);
        when(predictionRepository.findByStatus("SETTLED"))
                .thenReturn(allSettled);

        FanDashboardService.DashboardResponse response =
                dashboardService.getDashboard(alice);

        assertEquals(13, response.totalPoints());
        assertEquals(5, response.totalPredictions());
        assertEquals(3, response.settledPredictions());
        assertEquals(1, response.exactPredictions());
        assertEquals(1, response.adjacentPredictions());
        assertEquals(1, response.incorrectPredictions());
        assertEquals(33.33, response.accuracy());
        // Bob & Charlie are tied at #1 (20 pts, 100%); Alice is #3.
        assertEquals(3, response.rank());
        assertTrue(response.achievements().contains("First Exact Prediction"));
        verify(predictionRepository, never()).findAll();
    }

    @Test
    void getDashboard_returnsRankZeroWhenNoSettledPredictions() {
        User newbie = user(9L, "Newbie");

        when(predictionRepository.findByUser_IdOrderByCreatedAtDesc(9L))
                .thenReturn(List.of(prediction(newbie, "VOID", 0)));
        when(predictionRepository.findByStatus("SETTLED"))
                .thenReturn(List.of());

        FanDashboardService.DashboardResponse response =
                dashboardService.getDashboard(newbie);

        assertEquals(0, response.totalPoints());
        assertEquals(1, response.totalPredictions());
        assertEquals(0, response.settledPredictions());
        assertEquals(0.0, response.accuracy());
        assertEquals(0, response.rank());
        assertTrue(response.achievements().isEmpty());
    }

    private User user(Long id, String name) {
        User u = new User();
        ReflectionTestUtils.setField(u, "id", id);
        u.setName(name);
        return u;
    }

    private Prediction prediction(User user, String status, Integer points) {
        Prediction p = new Prediction();
        p.setUser(user);
        p.setStatus(status);
        p.setPoints(points);
        return p;
    }
}
