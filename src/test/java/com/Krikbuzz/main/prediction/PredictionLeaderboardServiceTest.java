package com.Krikbuzz.main.prediction;

import com.Krikbuzz.main.user.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PredictionLeaderboardServiceTest {

    @Mock
    private PredictionRepository predictionRepository;

    @InjectMocks
    private PredictionLeaderboardService leaderboardService;

    @Test
    void getLeaderboard_ranksCorrectlyAndExcludesPendingAndVoidFromAccuracy() {
        User alice = user(1L, "Alice");
        User bob = user(2L, "Bob");
        User charlie = user(3L, "Charlie");

        List<Prediction> predictions = List.of(
                prediction(alice, "SETTLED", 10),
                prediction(alice, "SETTLED", 3),
                prediction(alice, "VOID", 0),
                prediction(alice, "PENDING", 0),

                prediction(bob, "SETTLED", 10),
                prediction(bob, "SETTLED", 3),

                prediction(charlie, "SETTLED", 10),
                prediction(charlie, "SETTLED", 0),
                prediction(charlie, "SETTLED", null)
        );

        when(predictionRepository.findByMatch_IdOrderByCreatedAtDesc(10L))
                .thenReturn(predictions);

        List<PredictionLeaderboardService.LeaderboardEntry> result =
                leaderboardService.getLeaderboard(10L);

        assertEquals(3, result.size());

        // Alice and Bob tie on 13 pts and 50% accuracy -> alphabetical by name.
        assertEquals("Alice", result.get(0).name());
        assertEquals(13, result.get(0).totalPoints());
        assertEquals(4, result.get(0).totalPredictions());
        assertEquals(2, result.get(0).settledPredictions());
        assertEquals(1, result.get(0).exactPredictions());
        assertEquals(50.0, result.get(0).accuracy());

        assertEquals("Bob", result.get(1).name());
        assertEquals(13, result.get(1).totalPoints());

        assertEquals("Charlie", result.get(2).name());
        assertEquals(10, result.get(2).totalPoints());
        assertEquals(3, result.get(2).settledPredictions());
        assertEquals(33.33, result.get(2).accuracy());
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
