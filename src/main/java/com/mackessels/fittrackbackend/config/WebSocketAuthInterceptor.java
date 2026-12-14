package com.mackessels.fittrackbackend.config;

import com.mackessels.fittrackbackend.model.Role;
import com.mackessels.fittrackbackend.model.User;
import com.mackessels.fittrackbackend.repository.UserRepository;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.stereotype.Component;
import com.mackessels.fittrackbackend.service.WebSocketAccessService;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    private static final Pattern TRAINEE_TOPIC =
            Pattern.compile("^/topic/trainees/(\\d+)/food-entries$");

    private final JwtDecoder jwtDecoder;
    private final JwtAuthenticationConverter jwtAuthenticationConverter;
    private final WebSocketAccessService webSocketAccessService;
    private final WebSocketSessionRegistry sessionRegistry;

    public WebSocketAuthInterceptor(JwtDecoder jwtDecoder, JwtAuthenticationConverter jwtAuthenticationConverter, WebSocketAccessService webSocketAccessService, WebSocketSessionRegistry sessionRegistry)
    {
        this.jwtDecoder = jwtDecoder;
        this.jwtAuthenticationConverter = jwtAuthenticationConverter;
        this.webSocketAccessService = webSocketAccessService;
        this.sessionRegistry = sessionRegistry;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        if (StompCommand.CONNECT.equals(accessor.getCommand())
                || StompCommand.STOMP.equals(accessor.getCommand())) {

            String sessionId = accessor.getSessionId();
            if (sessionId == null) {
                throw new AccessDeniedException("Missing session ID");
            }

            Authentication authentication = authenticate(
                    accessor.getFirstNativeHeader("Authorization")
            );

            if (authentication == null) {
                throw new AccessDeniedException("Authentication failed");
            }

            accessor.setUser(authentication);
            sessionRegistry.register(sessionId, authentication);

        } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            authorizeSubscription(accessor);
        } else if (StompCommand.SEND.equals(accessor.getCommand())) {
            throw new AccessDeniedException("Client messages are not allowed");
        }

        return message;
    }

    private Authentication authenticate(String header) {
        if (header == null || !header.startsWith("Bearer ")) {
            throw new AccessDeniedException("Missing token");
        }
        try {
            Jwt jwt = jwtDecoder.decode(header.substring(7));
            return jwtAuthenticationConverter.convert(jwt);
        } catch (JwtException e) {
            throw new AccessDeniedException("Invalid token");
        }
    }

    private void authorizeSubscription(StompHeaderAccessor accessor) {
        if (accessor.getUser() == null) {
            throw new AccessDeniedException("Not authenticated");
        }

        String destination = accessor.getDestination();
        Matcher matcher = destination == null ? null : TRAINEE_TOPIC.matcher(destination);
        if (matcher == null || !matcher.matches()) {
            throw new AccessDeniedException("Destination not allowed");
        }

        Long traineeId = Long.valueOf(matcher.group(1));
        Long currentUserId = Long.valueOf(accessor.getUser().getName());

        if (!webSocketAccessService.canViewFoodEntries(currentUserId, traineeId)) {
            throw new AccessDeniedException("Subscription not allowed");
        }
    }
}