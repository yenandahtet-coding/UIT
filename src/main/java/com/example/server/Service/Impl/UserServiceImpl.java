
package com.example.server.Service.Impl;

import com.example.server.Config.ApiResponse;
import com.example.server.Config.LoginApiResponse;
//import com.example.server.Model.Profile;
import com.example.server.Model.User;
import com.example.server.Repository.ProfileRepository;
import com.example.server.Repository.UserRepository;
import com.example.server.Service.UserService;
import com.example.server.dto.Request.UserLoginRequestDto;
import com.example.server.dto.Request.UserRequestDto;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final String serviceKey;
    private final WebClient webClient; // anon key usage
    private final WebClient serviceClient; // service key usage

    public UserServiceImpl(
            @Qualifier("supabaseWebClient") WebClient webClient,
            @Qualifier("supabaseServiceClient") WebClient serviceClient,
            ProfileRepository profileRepository,
            UserRepository userRepository,
            SimpMessagingTemplate simpMessagingTemplate,
            @Value("${supabase.service-key}") String serviceKey
    ) {
        this.webClient = webClient;
        this.serviceClient = serviceClient;
        this.profileRepository = profileRepository;
        this.userRepository = userRepository;
        this.messagingTemplate = simpMessagingTemplate;
        this.serviceKey = serviceKey;
    }

    @Override
    public Mono<String> signUp(UserRequestDto userRequestDto) {
        Map<String, Object> body = Map.of(
                "email", userRequestDto.getEmail(),
                "password", userRequestDto.getPassword(),
                "options", Map.of(
                        "data", Map.of(
                                "username", userRequestDto.getUsername(),
                                "studentId", userRequestDto.getStudentId()
                        ),
                        "emailRedirectTo", "https://orbi-uit.vercel.app/auth"
                )
        );

        return webClient.post()
                .uri("/auth/v1/signup")
                .header("Prefer", "return=minimal")
                .bodyValue(body)
                .retrieve()
                .onStatus(status -> !status.is2xxSuccessful(),
                        clientResponse -> clientResponse.bodyToMono(String.class)
                                .map(bodyText -> new RuntimeException("Supabase error: " + bodyText))
                )
                .bodyToMono(Map.class)
                .flatMap(response -> {
                    if (response == null || !response.containsKey("id")) {
                        return Mono.just("Sign-up failed: no user ID returned");
                    }

                    // Blocking DB call wrapped properly
                    return Mono.fromCallable(() -> {
                                User user = new User();
                                user.setId(UUID.fromString((String) response.get("id")));
                                user.setUsername(userRequestDto.getUsername());
                                user.setStudentId(userRequestDto.getStudentId());
                                user.setCreatedAt(LocalDateTime.now());
                                return userRepository.save(user);
                            })
                            .subscribeOn(Schedulers.boundedElastic())
                            .then(Mono.just("Sign-up successful! Please check your email to confirm."));
                })
                .onErrorResume(e -> {
                    e.printStackTrace();
                    return Mono.just("Sign-up failed: " + e.getMessage());
                });
    }

    @Override
    public Mono<LoginApiResponse> login(UserLoginRequestDto userLoginRequestDto) {
        Map<String, Object> requestBody = Map.of(
                "email", userLoginRequestDto.getEmail(),
                "password", userLoginRequestDto.getPassword()
        );

        return webClient.post()
                .uri(uriBuilder -> uriBuilder
                        .path("/auth/v1/token")
                        .queryParam("grant_type", "password")
                        .build())
                .header("apikey", serviceKey)
                .bodyValue(requestBody)
                .retrieve()
                .bodyToMono(Map.class)
                .flatMap(tokenResponse -> {
                    if (tokenResponse == null || !tokenResponse.containsKey("access_token")) {
                        return Mono.just(LoginApiResponse.builder()
                                .success(0)
                                .code(401)
                                .message("Invalid email or password")
                                .build());
                    }

                    String accessToken = (String) tokenResponse.get("access_token");

                    return webClient.get()
                            .uri("/auth/v1/user")
                            .header("Authorization", "Bearer " + accessToken)
                            .retrieve()
                            .bodyToMono(Map.class)
                            .flatMap(userResponse -> {
                                String userId = (String) userResponse.get("id");
                                String email = (String) userResponse.get("email");

                                // Optimized DB Interaction
                                return Mono.fromCallable(() -> {
                                    UUID uuid = UUID.fromString(userId);

                                    // Fetch or Create logic
                                    User user = userRepository.findById(uuid).orElseGet(() -> {
                                        User newUser = new User();
                                        newUser.setId(uuid);
                                        newUser.setStudentId(UUID.randomUUID().toString().substring(0, 8));
                                        newUser.setUsername(email);
                                        newUser.setRole("USER");
                                        return userRepository.save(newUser);
                                    });

                                    Map<String, Object> data = Map.of(
                                            "accessToken", accessToken,
                                            "refreshToken", tokenResponse.get("refresh_token"),
                                            "userId", user.getId().toString(),
                                            "username", user.getUsername(),
                                            "role", user.getRole()
                                    );

                                    return LoginApiResponse.builder()
                                            .success(1)
                                            .code(200)
                                            .data(data)
                                            .message("Login successful")
                                            .build();
                                }).subscribeOn(Schedulers.boundedElastic());
                            });
                })
                .onErrorResume(WebClientResponseException.class, e ->
                        Mono.just(LoginApiResponse.builder()
                                .success(0)
                                .code(e.getStatusCode().value())
                                .message("Login failed: " + e.getResponseBodyAsString())
                                .build()))
                .onErrorResume(e ->
                        Mono.just(LoginApiResponse.builder()
                                .success(0)
                                .code(500)
                                .message("Internal server error: " + e.getMessage())
                                .build()));
    }

    @Override
    public Boolean checkUserExists(String email) {
        // This is pure HTTP, unlikely to cause DB issues, but blocking in reactive is risky.
        // Kept as-is per requirement, but ensure it doesn't leak threads.
        try {
            String url = "https://nyzqreuezhsujvimviha.supabase.co/auth/v1/admin/users";

            Map response = webClient.get()
                    .uri(url)
                    .header("apikey", serviceKey)
                    .header("Authorization", "Bearer " + serviceKey)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block(); // Blocking here is allowed if this method is not called within another reactive chain

            if (response == null || !response.containsKey("users")) {
                return false;
            }

            List<Map<String, Object>> users = (List<Map<String, Object>>) response.get("users");
            return users.stream().anyMatch(user -> email.equalsIgnoreCase((String) user.get("email")));
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    @Override
    public Boolean updatePassword(String email, String newPassword) {
        try {
            Map user = serviceClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/auth/v1/admin/users")
                            .queryParam("email", email)
                            .build())
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();

            if (user == null || user.get("users") == null) return false;

            List<Map<String, Object>> users = (List<Map<String, Object>>) user.get("users");
            if (users.isEmpty()) return false;

            String userId = (String) users.get(0).get("id");
            Map<String, String> body = Map.of("password", newPassword);

            serviceClient.put()
                    .uri("/auth/v1/admin/users/" + userId)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(Void.class)
                    .block();

            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * CRITICAL FIX: Fixed N+1 SELECT problem causing connection pool exhaustion.
     * Uses Batch Fetching (findAllById) instead of looping (findById).
     */
    @Override
    @Transactional(readOnly = true)
    public Mono<List<Map<String, Object>>> getAllUsersWithStudentId() {
        return serviceClient.get()
                .uri("/auth/v1/admin/users")
                .retrieve()
                .bodyToMono(Map.class)
                .flatMap(response -> {
                    // Get List of Auth Users
                    List<Map<String, Object>> authUsers = (response != null && response.containsKey("users"))
                            ? (List<Map<String, Object>>) response.get("users")
                            : new ArrayList<>();

                    if (authUsers.isEmpty()) {
                        return Mono.just(new ArrayList<Map<String, Object>>());
                    }

                    // Extract UUIDs
                    List<UUID> userIds = authUsers.stream()
                            .map(u -> UUID.fromString((String) u.get("id")))
                            .collect(Collectors.toList());

                    // Batch Fetch from Database (ONE Connection used)
                    return Mono.fromCallable(() -> {
                                // Single Query
                                List<User> dbUsers = userRepository.findAllById(userIds);
                                // Optional: Fetch profiles if needed, or join them
                                // Convert to Map for O(1) Access
                                return dbUsers.stream()
                                        .collect(Collectors.toMap(User::getId, Function.identity()));
                            }).subscribeOn(Schedulers.boundedElastic())
                            .map(dbUserMap -> {
                                // Merge Data in Memory
                                List<Map<String, Object>> mergedList = new ArrayList<>();
                                for (Map<String, Object> authUser : authUsers) {
                                    UUID uid = UUID.fromString((String) authUser.get("id"));
                                    User dbUser = dbUserMap.get(uid);

                                    String studentId = null;
                                    String name = null;
                                    String isAdmin = "USER";

                                    if (dbUser != null) {
                                        studentId = dbUser.getStudentId();
                                        name = dbUser.getUsername();
                                        isAdmin = dbUser.getRole();
                                    }

                                    Map<String, Object> userMap = new HashMap<>(authUser);
                                    userMap.put("studentId", studentId);
                                    userMap.put("userName", name);
                                    userMap.put("isAdmin", isAdmin);
                                    mergedList.add(userMap);
                                }
                                return mergedList;
                            });
                });
    }

    @Override
    public ApiResponse banUserForReadOnly(UserRequestDto userRequestDto) {
        // This method is synchronous/blocking, which is fine if called from a standard REST Controller.
        // If called from WebFlux controller, it should be wrapped in Mono.
        User user = userRepository.findById(UUID.fromString(userRequestDto.getId()))
                .orElseThrow(() -> new RuntimeException("User not found"));

        int banDays = userRequestDto.getBanDuration();
        LocalDateTime banEndTime = LocalDateTime.now().plusDays(banDays);

        user.setStatus("Banned");
        user.setBanEndTime(banEndTime);

        userRepository.save(user);

        messagingTemplate.convertAndSendToUser(userRequestDto.getStudentId(), "/queue/users", user);

        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.OK.value())
                .data(user)
                .message("User is now banned for " + banDays + " days")
                .build();
    }
}