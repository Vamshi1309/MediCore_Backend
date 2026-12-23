package com.vamshi.HospitalManagementSystem.auth.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

public class JwtUtilTest {
    private String secretKey = "test-key-test-key-test-key-test-key-test-key-test-key-test-key-test-key-test-key";

    private long accessTokenExpiration = 1000 * 60 * 5;

    private long refreshTokenExpiration = 1000 * 60 * 60;

    private JwtUtil jwtUtil;

    @BeforeEach
    public void setUp() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secretKey", secretKey);
        ReflectionTestUtils.setField(jwtUtil, "accessTokenExpiration", accessTokenExpiration);
        ReflectionTestUtils.setField(jwtUtil, "refreshTokenExpiration", refreshTokenExpiration);
    }

    private UserDetails createTestUser(String phone) {
        return User.withUsername(phone)
                .password("password")
                .roles("USER")
                .build();
    }

    @Test
    public void validateToken_sameUser_returnsTrue() {
        // Arrange
        UserDetails userDetails = createTestUser("9876543210");

        // Act
        String accessToken = jwtUtil.generateAccessToken(userDetails);

        // Assert
        assertTrue(jwtUtil.validateToken(accessToken, userDetails));
    }

    @Test
    public void generateAccessToken_validUser_containsPhoneNumber() {
        // Arrange
        UserDetails userDetails = createTestUser("9876543210");

        // Act
        String accessToken = jwtUtil.generateAccessToken(userDetails);

        // Assert
        assertEquals("9876543210", jwtUtil.extractPhoneNumber(accessToken));
    }

    @Test
    public void validateToken_differentUser_returnsFalse() {
        // Arrange
        UserDetails user1 = createTestUser("9876543210");
        UserDetails user2 = createTestUser("9234567890");

        // Act
        String accessToken = jwtUtil.generateAccessToken(user1);

        // Assert
        assertFalse(jwtUtil.validateToken(accessToken, user2));
    }
}
