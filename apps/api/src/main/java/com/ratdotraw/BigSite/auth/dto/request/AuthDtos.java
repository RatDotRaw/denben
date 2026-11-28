package com.ratdotraw.BigSite.auth.dto.request;

//import com.ratdotraw.BigSite.model.User;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(max = 42) String displayName,
            @NotBlank @Size(min = 8, max = 200) String password) {
    }

    public record LoginRequest(
            @NotBlank String email,
            @NotBlank String password) {
    }

//	public record UserResponse(String id, String email, String displayName, String status, Set<String> roles) {
//
//		public static UserResponse from(User user) {
//			return new UserResponse(
//					user.getId(),
//					user.getEmail(),
//					user.getDisplayName(),
//					user.getStatus().name(),
//					user.getRoles().stream()
//							.map(Enum::name)
//							.collect(Collectors.toCollection(TreeSet::new)));
//		}
//	}
}
