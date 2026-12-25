package com.brillo.catalog.security;

import java.util.List;

public record AdminActor(
        String staffId,
        String staffName,
        String staffEmail,
        String role,
        List<String> permissions) {

    public static final String ATTRIBUTE = AdminActor.class.getName();
}
