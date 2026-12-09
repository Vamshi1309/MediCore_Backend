package com.vamshi.HospitalManagementSystem.common.utils;

import org.springframework.stereotype.Component;

import com.vamshi.HospitalManagementSystem.exceptions.ResourceAlreadyExistsException;
import com.vamshi.HospitalManagementSystem.user.entities.UserEntity;
import com.vamshi.HospitalManagementSystem.user.repositories.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Single place that changes a user's phone number from a profile update.
 * The format (10 digits) is enforced by @Pattern on the request DTOs; this
 * adds the uniqueness check so one user cannot take another user's number.
 */
@Component
@RequiredArgsConstructor
public class PhoneNumberGuard {

    private final UserRepository userRepository;

    /** Sets the phone number if given; null means "leave unchanged". */
    public void changePhone(UserEntity user, String newPhone) {
        if (newPhone == null || newPhone.equals(user.getPhoneNumber())) {
            return;
        }
        if (userRepository.existsByPhoneNumber(newPhone)) {
            throw new ResourceAlreadyExistsException("Phone number is already in use");
        }
        user.setPhoneNumber(newPhone);
    }
}
