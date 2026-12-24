package com.vamshi.HospitalManagementSystem.auth.services;

import static org.junit.Assert.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.vamshi.HospitalManagementSystem.auth.dto.AuthResponse;
import com.vamshi.HospitalManagementSystem.auth.dto.PatientLoginRequest;
import com.vamshi.HospitalManagementSystem.auth.entities.RefreshTokenEntity;
import com.vamshi.HospitalManagementSystem.auth.repositories.RefreshTokenRepository;
import com.vamshi.HospitalManagementSystem.auth.security.JwtUtil;
import com.vamshi.HospitalManagementSystem.common.enums.Role;
import com.vamshi.HospitalManagementSystem.exceptions.ResourceNotFoundException;
import com.vamshi.HospitalManagementSystem.exceptions.UnauthorizedRoleException;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;
import com.vamshi.HospitalManagementSystem.user.repositories.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @InjectMocks
    private AuthServiceImpl authService;

    @Test
    public void patientLogin_withValidCredentials_shouldReturnAuthResponse() {

        // Arrange
        UserEntity userEntity = UserEntity.builder()
                .id(UUID.randomUUID())
                .phoneNumber("9876543211")
                .password("hashed-pw")
                .role(Role.PATIENT)
                .isActive(true)
                .build();

        PatientLoginRequest req = PatientLoginRequest.builder()
                .phoneNumber("9876543211")
                .password("password")
                .build();

        when(userRepository.findByPhoneNumber("9876543211")).thenReturn(Optional.of(userEntity));
        when(jwtUtil.generateAccessToken(any(UserDetails.class))).thenReturn("access-token");
        when(jwtUtil.generateRefreshToken(any(UserDetails.class))).thenReturn("refresh-token");
        when(refreshTokenRepository.save(any(RefreshTokenEntity.class))).thenReturn(new RefreshTokenEntity());

        // Act
        AuthResponse response = authService.patientLogin(req);

        // Assert
        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
        assertEquals("access-token", response.getAccessToken());
        assertEquals("refresh-token", response.getRefreshToken());
        verify(refreshTokenRepository).save(any(RefreshTokenEntity.class));
    }

    @Test
    public void throw_exception_when_userTypes_wrongPassword() {
        // Arrange
        PatientLoginRequest req = PatientLoginRequest.builder()
                .phoneNumber("9876543211")
                .password("password")
                .build();
        ArgumentCaptor<UsernamePasswordAuthenticationToken> captor = ArgumentCaptor
                .forClass(UsernamePasswordAuthenticationToken.class);

        when(authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.getPhoneNumber(),
                        req.getPassword())))
                .thenThrow(new BadCredentialsException("Invalid credentials"));

        // Assert
        BadCredentialsException ex = assertThrows(BadCredentialsException.class, () -> authService.patientLogin(req));
        assertEquals("Invalid credentials", ex.getMessage());
        verify(authenticationManager).authenticate(captor.capture());

        verify(jwtUtil, never()).generateAccessToken(any());
        verify(jwtUtil, never()).generateRefreshToken(any());

        UsernamePasswordAuthenticationToken token = captor.getValue();

        assertEquals("9876543211", token.getPrincipal());
        assertEquals("password", token.getCredentials());
    }

    @Test
    public void throw_exception_for_unknownUser() {
        PatientLoginRequest req = PatientLoginRequest.builder()
                .phoneNumber("9876543211")
                .password("password")
                .build();

        when(userRepository.findByPhoneNumber(anyString())).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> authService.patientLogin(req));

        verify(userRepository).findByPhoneNumber(anyString());
        verify(jwtUtil, never()).generateAccessToken(any());
        verify(jwtUtil, never()).generateRefreshToken(any());
        assertEquals("User not exist", ex.getMessage());
    }

    @Test
    public void throw_exception_when_accountDeactivated() {
        UserEntity user = UserEntity.builder()
                .phoneNumber("9876543211")
                .password("pass")
                .id(UUID.randomUUID())
                .role(Role.PATIENT)
                .isActive(false).build();

        PatientLoginRequest req = PatientLoginRequest.builder()
                .phoneNumber("9876543211")
                .password("password")
                .build();

        when(userRepository.findByPhoneNumber(req.getPhoneNumber())).thenReturn(Optional.of(user));

        UnauthorizedRoleException ex = assertThrows(UnauthorizedRoleException.class,
                () -> authService.patientLogin(req));

        verify(userRepository).findByPhoneNumber(anyString());
        verify(jwtUtil, never()).generateAccessToken(any());
        verify(jwtUtil, never()).generateRefreshToken(any());
        assertEquals("Account is deactivated", ex.getMessage());
    }

    @Test
    public void throw_exception_when_user_with_anotherRole_acceses_patientLogin() {
        UserEntity doc = UserEntity.builder()
                .phoneNumber("9876543211")
                .password("pass")
                .id(UUID.randomUUID())
                .role(Role.DOCTOR)
                .isActive(true)
                .build();

        PatientLoginRequest req = PatientLoginRequest.builder()
                .phoneNumber("9876543211")
                .password("password")
                .build();

        when(userRepository.findByPhoneNumber(req.getPhoneNumber())).thenReturn(Optional.of(doc));

        UnauthorizedRoleException ex = assertThrows(UnauthorizedRoleException.class,
                () -> authService.patientLogin(req));

        verify(userRepository).findByPhoneNumber(anyString());
        verify(jwtUtil, never()).generateAccessToken(any());
        verify(jwtUtil, never()).generateRefreshToken(any());
        assertEquals("Please use staff login", ex.getMessage());
    }
}