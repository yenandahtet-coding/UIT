package com.example.server.Service;

import com.example.server.Config.ApiResponse;
import com.example.server.Model.User;

import java.util.UUID;

public interface CheckBanService {
    ApiResponse checkBanUser(UUID userId);
    ApiResponse checkUserStatus(User user);
}
