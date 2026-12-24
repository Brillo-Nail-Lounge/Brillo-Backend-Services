package com.brillo.auth.dto;

import com.brillo.auth.entity.User;

public record AuthUserDto(String id, String name, String email) {

    public static AuthUserDto from(User user) {
        return new AuthUserDto(user.getId(), user.getName(), user.getEmail());
    }
}
