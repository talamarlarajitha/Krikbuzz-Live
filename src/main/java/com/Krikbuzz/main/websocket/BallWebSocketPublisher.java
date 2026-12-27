package com.Krikbuzz.main.websocket;

import com.Krikbuzz.main.match.match.Ball;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class BallWebSocketPublisher {

    private final SimpMessagingTemplate messagingTemplate;

    public BallWebSocketPublisher(
            SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void broadcastBall(Ball ball) {

        Map<String, Object> message = new LinkedHashMap<>();

        message.put("type", "ball");
        message.put("seq", ball.getSeq());
        message.put("innings", ball.getInnings());
        message.put("overNumber", ball.getOverNumber());
        message.put("deliveryNumber", ball.getDeliveryNumber());
        message.put("legalBall", ball.isLegalBall());
        message.put("runsOffBat", ball.getRunsOffBat());
        message.put("extras", ball.getExtras());
        message.put("totalRuns", ball.getTotalRuns());
        message.put("wicket", ball.isWicket());
        message.put("wicketType", ball.getWicketType());
        message.put("extraType", ball.getExtraType());
        message.put("batsman", ball.getBatsman());
        message.put("bowler", ball.getBowler());

        Long matchId = ball.getMatch().getId();

        messagingTemplate.convertAndSend(
                "/topic/matches/" + matchId,
                message
        );
    }
}
