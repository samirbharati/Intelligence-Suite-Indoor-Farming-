package com.indoorfarming.service;

import com.indoorfarming.dto.*;
import com.indoorfarming.entity.EnvironmentRecord;
import com.indoorfarming.entity.User;
import com.indoorfarming.repository.EnvironmentRecordRepository;
import com.indoorfarming.service.EnvironmentService;
import com.indoorfarming.service.SubscriptionCheckService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EnvironmentServiceImpl implements EnvironmentService {

    private final EnvironmentRecordRepository repository;
    private final SubscriptionCheckService subscriptionCheck;

    /**
     * Constructor injection
     */

    @Override
    public EnvironmentRecordResponseDto save(EnvironmentRecordRequestDto dto, User user) {

        // ✅ STEP 1: Check if user has active subscription
        subscriptionCheck.requireActiveSubscription(user);

        // ✅ STEP 2: Use AI suggestion from frontend (n8n) if provided
        String aiSuggestion = dto.getAiSuggestion();
        if (aiSuggestion == null || aiSuggestion.trim().isEmpty()) {
            aiSuggestion = "No AI suggestions available. Please ensure the frontend is properly configured.";
        }

        // ✅ STEP 3: Save record to database
        EnvironmentRecord record = EnvironmentRecord.builder()
                .user(user)
                .cropType(dto.getCropType())
                .temperature(dto.getTemperature())
                .humidity(dto.getHumidity())
                .moisture(dto.getMoisture())
                .lightIntensity(dto.getLightIntensity())
                .aiSuggestion(aiSuggestion)
                .recordedAt(LocalDateTime.now())
                .build();

        EnvironmentRecord saved = repository.save(record);

        // ✅ STEP 4: Return response
        return toResponse(saved);
    }

    @Override
    public List<EnvironmentRecordResponseDto> getUserRecords(User user) {
        
        // Check subscription
        subscriptionCheck.requireActiveSubscription(user);

        return repository.findByUser(user)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public void deleteRecord(Long id, User user) {
        EnvironmentRecord record = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Record not found"));
        
        if (!record.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Unauthorized: You can only delete your own records");
        }
        
        repository.delete(record);
    }

    private EnvironmentRecordResponseDto toResponse(EnvironmentRecord record) {
        return EnvironmentRecordResponseDto.builder()
                .id(record.getId())
                .temperature(record.getTemperature())
                .humidity(record.getHumidity())
                .moisture(record.getMoisture())
                .lightIntensity(record.getLightIntensity())
                .aiSuggestion(record.getAiSuggestion())
                .cropType(record.getCropType())
                .recordedAt(record.getRecordedAt())
                .build();
    }
}