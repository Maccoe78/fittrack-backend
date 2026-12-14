package com.mackessels.fittrackbackend.integration;

import com.mackessels.fittrackbackend.dto.FoodEntryRequestDTO;
import com.mackessels.fittrackbackend.model.Role;
import com.mackessels.fittrackbackend.model.User;
import com.mackessels.fittrackbackend.repository.UserRepository;
import com.mackessels.fittrackbackend.service.FoodEntryService;
import com.mackessels.fittrackbackend.service.JwtService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.util.concurrent.ExecutionException;

import java.lang.reflect.Type;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class WebSocketIntegrationTest {

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private FoodEntryService foodEntryService;

    private WebSocketStompClient stompClient;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new JacksonJsonMessageConverter());
    }

    @AfterEach
    void tearDown() {
        stompClient.stop();
    }

    private User createUser(String name, Role role) {
        return userRepository.save(new User(null, name, "secret", role));
    }

    private StompSession connect(User user) throws Exception {
        StompHeaders headers = new StompHeaders();
        headers.add("Authorization", "Bearer " + jwtService.createToken(user));

        return stompClient.connectAsync(
                "ws://localhost:" + port + "/ws",
                new WebSocketHttpHeaders(),
                headers,
                new StompSessionHandlerAdapter() {}
        ).get(5, TimeUnit.SECONDS);
    }

    @SuppressWarnings("unchecked")
    private BlockingQueue<Map<String, Object>> subscribe(StompSession session, Long traineeId) throws InterruptedException {
        BlockingQueue<Map<String, Object>> messages = new LinkedBlockingQueue<>();

        session.subscribe("/topic/trainees/" + traineeId + "/food-entries",
                new StompFrameHandler() {
                    @Override
                    public Type getPayloadType(StompHeaders headers) {
                        return Map.class;
                    }

                    @Override
                    public void handleFrame(StompHeaders headers, Object payload) {
                        messages.add((Map<String, Object>) payload);
                    }
                });
        Thread.sleep(500);
        return messages;
    }

    private void addFoodEntry(User trainee, String foodName) {
        foodEntryService.addFoodEntry(new FoodEntryRequestDTO(foodName, 60), trainee.getId());
    }

    @Test
    void assignedCoach_receivesNewFoodEntry() throws Exception {
        User coach = createUser("coach", Role.COACH);
        User trainee = createUser("trainee", Role.TRAINEE);
        trainee.setCoach(coach);
        userRepository.save(trainee);

        StompSession session = connect(coach);
        BlockingQueue<Map<String, Object>> messages = subscribe(session, trainee.getId());

        addFoodEntry(trainee, "Apple");

        Map<String, Object> message = messages.poll(5, TimeUnit.SECONDS);
        assertNotNull(message, "Coach should receive the food entry");
        assertEquals("Apple", message.get("foodName"));
    }

    @Test
    void admin_receivesNewFoodEntry() throws Exception {
        User admin = createUser("admin", Role.ADMIN);
        User trainee = createUser("trainee", Role.TRAINEE);

        StompSession session = connect(admin);
        BlockingQueue<Map<String, Object>> messages = subscribe(session, trainee.getId());

        addFoodEntry(trainee, "Banana");

        Map<String, Object> message = messages.poll(5, TimeUnit.SECONDS);
        assertNotNull(message, "Admin should receive the food entry");
        assertEquals("Banana", message.get("foodName"));
    }

    @Test
    void coachOfAnotherTrainee_doesNotReceiveFoodEntry() throws Exception {
        User coach = createUser("coach", Role.COACH);
        User otherCoach = createUser("other-coach", Role.COACH);
        User trainee = createUser("trainee", Role.TRAINEE);
        trainee.setCoach(otherCoach);
        userRepository.save(trainee);

        StompSession session = connect(coach);
        BlockingQueue<Map<String, Object>> messages = subscribe(session, trainee.getId());

        addFoodEntry(trainee, "Apple");

        assertNull(messages.poll(2, TimeUnit.SECONDS));
    }

    @Test
    void coach_stopsReceivingFoodEntriesAfterBeingUnassigned() throws Exception {
        User coach = createUser("coach", Role.COACH);
        User trainee = createUser("trainee", Role.TRAINEE);
        trainee.setCoach(coach);
        trainee = userRepository.save(trainee);

        StompSession session = connect(coach);
        BlockingQueue<Map<String, Object>> messages = subscribe(session, trainee.getId());

        addFoodEntry(trainee, "Apple");
        assertNotNull(messages.poll(5, TimeUnit.SECONDS),
                "Coach should receive entries while assigned");

        trainee.setCoach(null);
        userRepository.save(trainee);

        addFoodEntry(trainee, "Banana");
        assertNull(messages.poll(2, TimeUnit.SECONDS),
                "Coach must not receive entries after being unassigned");
    }

    @Test
    void connectWithInvalidToken_isRejected() throws Exception {
        CountDownLatch connected = new CountDownLatch(1);
        StompHeaders headers = new StompHeaders();
        headers.add("Authorization", "Bearer not-a-valid-token");

        stompClient.connectAsync(
                "ws://localhost:" + port + "/ws",
                new WebSocketHttpHeaders(),
                headers,
                new StompSessionHandlerAdapter() {
                    @Override
                    public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                        connected.countDown();
                    }
                });

        assertFalse(connected.await(2, TimeUnit.SECONDS),
                "Connection with an invalid token must not be established");
    }

    @Test
    void allowedOrigin_canOpenWebSocket() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            WebSocket socket = client.newWebSocketBuilder()
                    .header("Origin", "http://localhost:5173")
                    .buildAsync(
                            URI.create("ws://localhost:" + port + "/ws"),
                            new WebSocket.Listener() {}
                    )
                    .get(5, TimeUnit.SECONDS);

            assertFalse(socket.isOutputClosed());

            socket.sendClose(WebSocket.NORMAL_CLOSURE, "Test completed")
                    .get(5, TimeUnit.SECONDS);
        }
    }

    @Test
    void unknownOrigin_isRejected() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            ExecutionException exception = assertThrows(
                    ExecutionException.class,
                    () -> client.newWebSocketBuilder()
                            .header("Origin", "http://untrusted.example")
                            .buildAsync(
                                    URI.create("ws://localhost:" + port + "/ws"),
                                    new WebSocket.Listener() {}
                            )
                            .get(5, TimeUnit.SECONDS)
            );

            WebSocketHandshakeException handshakeException = assertInstanceOf(
                    WebSocketHandshakeException.class,
                    exception.getCause()
            );
            assertEquals(403, handshakeException.getResponse().statusCode());
        }
    }
}