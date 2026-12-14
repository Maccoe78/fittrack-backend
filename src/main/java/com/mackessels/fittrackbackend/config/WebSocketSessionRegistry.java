package com.mackessels.fittrackbackend.config;

import org.springframework.context.event.EventListener;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class WebSocketSessionRegistry {

    private final Map<String, Authentication> sessions = new ConcurrentHashMap<>();

    public void register(String sessionId, Authentication authentication) {
        sessions.put(sessionId, authentication);
    }

    public Optional<Authentication> findAuthentication(String sessionId) {
        return Optional.ofNullable(sessions.get(sessionId));
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        sessions.remove(event.getSessionId());
    }
}