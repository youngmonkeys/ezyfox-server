package com.tvd12.ezyfoxserver.nio.websocket;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class EzyWsOriginValidator {

    private final Set<String> allowedOrigins;

    public EzyWsOriginValidator(Collection<String> allowedOrigins) {
        Set<String> origins = new HashSet<>();
        if (allowedOrigins != null) {
            for (String origin : allowedOrigins) {
                String normalized = normalize(origin);
                if (!normalized.isEmpty()) {
                    origins.add(normalized);
                }
            }
        }
        this.allowedOrigins = Collections.unmodifiableSet(origins);
    }

    public boolean isAllowed(String origin) {
        if (allowedOrigins.isEmpty() || origin == null) {
            return true;
        }
        return allowedOrigins.contains(normalize(origin));
    }

    private static String normalize(String origin) {
        if (origin == null) {
            return "";
        }
        String answer = origin.trim().toLowerCase(Locale.ENGLISH);
        while (answer.endsWith("/")) {
            answer = answer.substring(0, answer.length() - 1);
        }
        return answer;
    }
}
