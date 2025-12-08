package com.example.server.Service;

import com.example.server.Config.ApiResponse;
import com.example.server.Config.LoginApiResponse;
import com.example.server.dto.Request.UserLoginRequestDto;
import com.example.server.dto.Request.UserRequestDto;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

public interface UserService {

//    String signUp(UserRequestDto userRequestDto);
    Mono<String> signUp(UserRequestDto userRequestDto);
    Mono<LoginApiResponse> login(UserLoginRequestDto userLoginRequestDto);
//    boolean checkUserExists(String email);;
//    boolean updatePassword(String email, String newPassword);
    Mono<Boolean> checkUserExists(String email);
    Mono<Boolean> updatePassword(String email, String newPassword);
//    List<Map<String, Object>> getAllUsersWithStudentId();
    Mono<List<Map<String, Object>>> getAllUsersWithStudentId();
    ApiResponse banUserForReadOnly(UserRequestDto userRequestDto);

}
