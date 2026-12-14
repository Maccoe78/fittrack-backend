package com.mackessels.fittrackbackend.config;

import com.mackessels.fittrackbackend.service.WebSocketAccessService;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class WebSocketOutboundInterceptor implements ChannelInterceptor {

    private static final Pattern FOOD_ENTRY_TOPIC =
            Pattern.compile("^/topic/trainees/(\\d+)/food-entries$");

    private final WebSocketSessionRegistry sessionRegistry;
    private final WebSocketAccessService accessService;
    private final JwtDecoder jwtDecoder;

    public WebSocketOutboundInterceptor(WebSocketSessionRegistry sessionRegistry, WebSocketAccessService accessService, JwtDecoder jwtDecoder)
    {
        this.sessionRegistry = sessionRegistry;
        this.accessService = accessService;
        this.jwtDecoder = jwtDecoder;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        SimpMessageType type =
                SimpMessageHeaderAccessor.getMessageType(message.getHeaders());

        if (type != SimpMessageType.MESSAGE) {
            return message;
        }

        String destination = SimpMessageHeaderAccessor.getDestination(message.getHeaders());

        if (destination == null || !destination.startsWith("/topic/")) {
            return message;
        }

        Matcher matcher = FOOD_ENTRY_TOPIC.matcher(destination);
        if (!matcher.matches()) {
            return null;
        }

        String sessionId = SimpMessageHeaderAccessor.getSessionId(message.getHeaders());

        if (sessionId == null) {
            return null;
        }

        Authentication authentication = sessionRegistry
                .findAuthentication(sessionId)
                .orElse(null);

        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            return null;
        }

        try {
            Jwt jwt = jwtDecoder.decode(jwtAuthentication.getToken().getTokenValue());

            if (jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(Instant.now())) {
                return null;
            }

            Long userId = Long.valueOf(jwt.getSubject());
            Long traineeId = Long.valueOf(matcher.group(1));

            if (!accessService.canViewFoodEntries(userId, traineeId)) {
                return null;
            }

            return message;
        } catch (JwtException | NumberFormatException e) {
            return null;
        }
    }
}