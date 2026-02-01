package com.indoorfarming.service;

import com.indoorfarming.dto.VendorProfileDto;
import com.indoorfarming.entity.Role;
import com.indoorfarming.entity.VendorProfile;
import com.indoorfarming.entity.VendorRequest;
import com.indoorfarming.entity.VendorRequestStatus;
import com.indoorfarming.entity.User;
import com.indoorfarming.repository.VendorProfileRepository;
import com.indoorfarming.repository.VendorRequestRepository;
import com.indoorfarming.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class VendorServiceImpl implements VendorService {

    private final VendorProfileRepository repository;
    private final UserRepository userRepository;
    private final VendorRequestRepository vendorRequestRepository;

    @Override
    public VendorProfileDto createOrUpdate(VendorProfileDto dto, User vendor) {

        VendorProfile profile = repository.findByUser(vendor)
                .orElse(new VendorProfile());

        profile.setUser(vendor);
        profile.setShopName(dto.getShopName());
        profile.setGstNumber(dto.getGstNumber());
        profile.setAddress(dto.getAddress());
        profile.setDescription(dto.getDescription());
        profile.setContactEmail(dto.getContactEmail());
        profile.setContactPhone(dto.getContactPhone());
        profile.setApprovalStatus("PENDING");

        repository.save(profile);

        return dto;
    }

    @Override
    public VendorProfileDto applyAsVendor(VendorProfileDto dto, User user) {
        
        // Check if user already has a pending request
        vendorRequestRepository.findByUserId(user.getId()).ifPresent(existingRequest -> {
            if (existingRequest.getStatus() == VendorRequestStatus.PENDING) {
                throw new RuntimeException("You already have a pending vendor request");
            }
        });
        
        // Create vendor request for admin approval
        VendorRequest request = VendorRequest.builder()
                .user(user)
                .shopName(dto.getShopName())
                .gstNumber(dto.getGstNumber())
                .address(dto.getAddress())
                .description(dto.getDescription())
                .contactEmail(dto.getContactEmail())
                .contactPhone(dto.getContactPhone())
                .status(VendorRequestStatus.PENDING)
                .requestedAt(java.time.LocalDateTime.now())
                .build();
        
        vendorRequestRepository.save(request);
        
        return dto;
    }

    @Override
    public VendorProfileDto getProfile(User vendor) {

        VendorProfile profile = repository.findByUser(vendor)
                .orElseThrow(() -> new RuntimeException("Vendor profile not found"));

        return VendorProfileDto.builder()
                .shopName(profile.getShopName())
                .gstNumber(profile.getGstNumber())
                .address(profile.getAddress())
                .description(profile.getDescription())
                .contactEmail(profile.getContactEmail())
                .contactPhone(profile.getContactPhone())
                .build();
    }
}
