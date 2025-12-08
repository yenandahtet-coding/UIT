package com.example.server.Service.Impl;

import com.example.server.Config.ApiResponse;
import com.example.server.Config.exceptions.EntityNotFoundException;
import com.example.server.Model.User;
import com.example.server.Repository.UserRepository;
import com.example.server.Service.CheckBanService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@Transactional
@RequiredArgsConstructor
public class CheckBanUserServiceImpl implements CheckBanService {
    
    private final UserRepository userRepository;

    @Override
    public ApiResponse checkBanUser(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new EntityNotFoundException("User not found"));
        
        if ("Banned".equals(user.getStatus())) {
            if (user.getBanEndTime().isBefore(LocalDateTime.now())) {
                user.setStatus("Active");
                user.setBanEndTime(null);
                userRepository.save(user);
            } else {
                return ApiResponse.builder()
                        .success(0)
                        .code(HttpStatus.OK.value())
                        .data(null)
                        .message("You are banned until " + user.getBanEndTime())
                        .build();
            }
        }
        return null;
    }
    
    @Override
    public ApiResponse checkUserStatus(User user) {
        
        if ("Banned".equals(user.getStatus())) {
            if (user.getBanEndTime().isBefore(LocalDateTime.now())) {
                user.setStatus("Active");
                user.setBanEndTime(null);
                userRepository.save(user);
            } else {
                return ApiResponse.builder()
                        .success(0)
                        .code(HttpStatus.OK.value())
                        .data(null)
                        .message("You are banned until " + user.getBanEndTime())
                        .build();
            }
        }
        return null;
    }
}
