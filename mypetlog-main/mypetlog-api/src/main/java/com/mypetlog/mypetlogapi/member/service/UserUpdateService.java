package com.mypetlog.mypetlogapi.member.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.embed.Address;
import com.mypetlog.entity.user.UserAddress;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.member.dto.UserUpdateRequest;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserAPIRepository;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserAddressRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
@Transactional
public class UserUpdateService {

    private final UserAPIRepository userRepository;
    private final UserAddressRepository addressRepository;
    private final PasswordEncoder passwordEncoder;

    public void updateUser(UserUpdateRequest dto) {
        Users user = userRepository.findById(dto.getUserId())
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        if (dto.getNickname() != null) user.setNickname(dto.getNickname());
        if (dto.getEmail() != null) user.setEmail(dto.getEmail());
        if (dto.getGender() != null) user.setGender(dto.getGender());
        if (dto.getBirthDate() != null) {
            user.setBirthDate(dto.getBirthDate().isBlank() ? null : LocalDate.parse(dto.getBirthDate()));
        }
        if (dto.getProfileImageUrl() != null) user.setProfileImageUrl(dto.getProfileImageUrl());

        if (dto.getNewPassword() != null && dto.getCurrentPassword() != null) {
            if (!passwordEncoder.matches(dto.getCurrentPassword(), user.getPasswordHash())) {
                throw new CustomException(ErrorCode.INVALID_PASSWORD);
            }
            user.setPasswordHash(passwordEncoder.encode(dto.getNewPassword()));
        }

        boolean hasAddressUpdate = dto.getCity() != null || dto.getCountry() != null
                || dto.getState() != null || dto.getStreet() != null || dto.getZipCode() != null
                || dto.getReceiverName() != null || dto.getReceiverPhone() != null
                || dto.getDeliveryMemo() != null;

        if (hasAddressUpdate) {
            UserAddress address = addressRepository.findByUserIdAndIsDefaultTrue(user.getId())
                    .orElseGet(() -> {
                        return addressRepository.findFirstByUserId(user.getId())
                                .map(existing -> {
                                    existing.setIsDefault(true);
                                    return existing;
                                })
                                .orElseThrow(() -> new CustomException(ErrorCode.ADDRESS_NOT_FOUND));
                    });

            Address embeddedAddress = Address.builder()
                    .city(dto.getCity() != null ? dto.getCity() : address.getAddress().getCity())
                    .country(dto.getCountry() != null ? dto.getCountry() : address.getAddress().getCountry())
                    .state(dto.getState() != null ? dto.getState() : address.getAddress().getState())
                    .street(dto.getStreet() != null ? dto.getStreet() : address.getAddress().getStreet())
                    .zipCode(dto.getZipCode() != null ? dto.getZipCode() : address.getAddress().getZipCode())
                    .build();

            address.setAddress(embeddedAddress);
            if (dto.getDeliveryMemo() != null) address.setDeliveryMemo(dto.getDeliveryMemo());
            if (dto.getReceiverName() != null) address.setReceiverName(dto.getReceiverName());
            if (dto.getReceiverPhone() != null) address.setReceiverPhone(dto.getReceiverPhone());

            addressRepository.save(address);
        }
    }
}
