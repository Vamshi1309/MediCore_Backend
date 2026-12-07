package com.vamshi.HospitalManagementSystem.auth.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import com.vamshi.HospitalManagementSystem.auth.dto.AuthResponse;
import com.vamshi.HospitalManagementSystem.auth.dto.PatientLoginRequest;
import com.vamshi.HospitalManagementSystem.auth.entities.RefreshTokenEntity;
import com.vamshi.HospitalManagementSystem.auth.repositories.RefreshTokenRepository;
import com.vamshi.HospitalManagementSystem.auth.security.JwtUtil;
import com.vamshi.HospitalManagementSystem.common.enums.Role;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;
import com.vamshi.HospitalManagementSystem.user.repositories.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {
    @Mock
    UserRepository userRepository;
    @Mock
    AuthenticationManager authenticationManager;
    @Mock
    JwtUtil jwtUtil;
    @Mock
    RefreshTokenRepository refreshTokenRepository;

    @InjectMocks
    AuthServiceImpl authService;

    @Test
    public void patientLogin_withValidCredentials_returnsTokens() {
        // Arrange
        PatientLoginRequest request = PatientLoginRequest.builder()
                .phoneNumber("9999999990")
                .password("test@123")
                .build();

        UserEntity user = UserEntity.builder()
                .id(UUID.randomUUID())
                .name("vamshi")
                .phoneNumber("9999999990")
                .password("hashed-pw")
                .role(Role.PATIENT)
                .isActive(true)
                .build();

        when(userRepository.findByPhoneNumber(request.getPhoneNumber())).thenReturn(Optional.of(user));
        when(jwtUtil.generateAccessToken(any(UserDetails.class))).thenReturn("access-token");
        when(jwtUtil.generateRefreshToken(any(UserDetails.class))).thenReturn("refresh-token");

        // Act
        AuthResponse response = authService.patientLogin(request);

        // Assert
        assertEquals("access-token", response.getAccessToken());
        assertEquals("refresh-token", response.getRefreshToken());

        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
        verify(refreshTokenRepository).save(any(RefreshTokenEntity.class));
    }
}