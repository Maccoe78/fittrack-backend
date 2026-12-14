package com.mackessels.fittrackbackend.unit;

import com.mackessels.fittrackbackend.config.WebSocketAuthInterceptor;
import com.mackessels.fittrackbackend.config.WebSocketSessionRegistry;
import com.mackessels.fittrackbackend.repository.UserRepository;
import com.mackessels.fittrackbackend.service.WebSocketAccessService;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import com.mackessels.fittrackbackend.model.Role;
import com.mackessels.fittrackbackend.model.User;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.messaging.support.MessageHeaderAccessor;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.when;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class WebSocketAuthInterceptorUnitTest {

    private final JwtDecoder jwtDecoder = mock(JwtDecoder.class);
    private final JwtAuthenticationConverter jwtAuthenticationConverter = mock(JwtAuthenticationConverter.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final WebSocketSessionRegistry sessionRegistry = new WebSocketSessionRegistry();

    private final WebSocketAuthInterceptor interceptor =
            new WebSocketAuthInterceptor(
                    jwtDecoder,
                    jwtAuthenticationConverter,
                    new WebSocketAccessService(userRepository),
                    sessionRegistry
            );

    private final MessageChannel channel = mock(MessageChannel.class);

    @Test
    void sendToTopic_isRejected() {
        assertSendRejected("/topic/trainees/1/food-entries");
    }

    @Test
    void sendToApplicationDestination_isRejected() {
        assertSendRejected("/app/test");
    }

    @Test
    void admin_canSubscribeToTraineeTopic() {
        User admin = new User(1L, "admin", "password", Role.ADMIN);
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        Message<byte[]> message = subscribeMessage(
                1L, "/topic/trainees/12/food-entries"
        );

        assertSame(message, interceptor.preSend(message, channel));
    }

    @Test
    void assignedCoach_canSubscribeToTraineeTopic() {
        User coach = new User(1L, "coach", "password", Role.COACH);
        User trainee = new User(12L, "trainee", "password", Role.TRAINEE);
        trainee.setCoach(coach);

        when(userRepository.findById(1L)).thenReturn(Optional.of(coach));
        when(userRepository.findById(12L)).thenReturn(Optional.of(trainee));

        Message<byte[]> message = subscribeMessage(
                1L, "/topic/trainees/12/food-entries"
        );

        assertSame(message, interceptor.preSend(message, channel));
    }

    @Test
    void otherCoach_cannotSubscribeToTraineeTopic() {
        User coach = new User(1L, "coach", "password", Role.COACH);
        User otherCoach = new User(2L, "other-coach", "password", Role.COACH);
        User trainee = new User(12L, "trainee", "password", Role.TRAINEE);
        trainee.setCoach(otherCoach);

        when(userRepository.findById(1L)).thenReturn(Optional.of(coach));
        when(userRepository.findById(12L)).thenReturn(Optional.of(trainee));

        Message<byte[]> message = subscribeMessage(
                1L, "/topic/trainees/12/food-entries"
        );

        assertThrows(AccessDeniedException.class,
                () -> interceptor.preSend(message, channel));
    }

    @Test
    void trainee_cannotSubscribeToTraineeTopic() {
        User trainee = new User(1L, "trainee", "password", Role.TRAINEE);
        when(userRepository.findById(1L)).thenReturn(Optional.of(trainee));

        Message<byte[]> message = subscribeMessage(
                1L, "/topic/trainees/12/food-entries"
        );

        assertThrows(AccessDeniedException.class,
                () -> interceptor.preSend(message, channel));
    }

    @Test
    void unknownTopic_isRejected() {
        Message<byte[]> message = subscribeMessage(1L, "/topic/other");

        assertThrows(AccessDeniedException.class,
                () -> interceptor.preSend(message, channel));
    }

    @Test
    void unauthenticatedSubscription_isRejected() {
        Message<byte[]> message = subscribeMessage(
                null, "/topic/trainees/12/food-entries"
        );

        assertThrows(AccessDeniedException.class,
                () -> interceptor.preSend(message, channel));
    }

    @Test
    void connect_withValidTokenAuthenticatesUser() {
        Jwt jwt = mock(Jwt.class);
        var authentication = new UsernamePasswordAuthenticationToken(
                "1", null, java.util.List.of()
        );

        when(jwtDecoder.decode("valid-token")).thenReturn(jwt);
        when(jwtAuthenticationConverter.convert(jwt)).thenReturn(authentication);

        Message<byte[]> message = connectMessage("Bearer valid-token");

        assertSame(message, interceptor.preSend(message, channel));

        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        assertSame(authentication, accessor.getUser());
        assertSame(authentication, sessionRegistry.findAuthentication("session-1").orElseThrow());
    }

    @Test
    void connect_withoutTokenIsRejected() {
        Message<byte[]> message = connectMessage(null);

        assertThrows(AccessDeniedException.class,
                () -> interceptor.preSend(message, channel));
    }

    @Test
    void connect_withInvalidTokenIsRejected() {
        when(jwtDecoder.decode("invalid-token"))
                .thenThrow(new BadJwtException("Invalid token"));

        Message<byte[]> message = connectMessage("Bearer invalid-token");

        assertThrows(AccessDeniedException.class,
                () -> interceptor.preSend(message, channel));
    }

    private void assertSendRejected(String destination) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setDestination(destination);
        accessor.setSessionId("session-1");
        accessor.setLeaveMutable(true);

        Message<byte[]> message = MessageBuilder.createMessage(
                new byte[0], accessor.getMessageHeaders()
        );

        assertThrows(AccessDeniedException.class,
                () -> interceptor.preSend(message, channel));
    }

    private Message<byte[]> subscribeMessage(Long userId, String destination) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination(destination);

        if (userId != null) {
            accessor.setUser(new UsernamePasswordAuthenticationToken(
                    userId.toString(), null
            ));
        }

        accessor.setSessionId("session-1");
        accessor.setLeaveMutable(true);

        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private Message<byte[]> connectMessage(String authorization) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);

        if (authorization != null) {
            accessor.setNativeHeader("Authorization", authorization);
        }

        accessor.setSessionId("session-1");
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}