package com.example.server.Service.Impl;

import com.example.server.Config.ApiResponse;
import com.example.server.Config.LoginApiResponse;
import com.example.server.Model.Profile;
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
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.LocalDateTime;
import java.util.*;

@Service
@Transactional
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

//    public UserServiceImpl(UserRepository userRepository,
//                           @Value("${supabase.url}") String supabaseUrl,
//                           @Value("${supabase.anon.key}") String anonKey,
//                           @Value("${supabase.service-key}") String serviceKey, ProfileRepository profileRepository, SimpMessagingTemplate messagingTemplate) { // Use anon key
//        this.userRepository = userRepository;
//        this.serviceKey = serviceKey; // SAVE FOR LATER USE
//        this.anonKey = anonKey;       // SAVE FOR LATER USE
//        this.messagingTemplate = messagingTemplate;
//
//        this.webClient = WebClient.builder()
//                .baseUrl(supabaseUrl + "/auth/v1")
//                .defaultHeader("apikey", anonKey)  // Anon key is enough
//                .defaultHeader("Authorization", "Bearer " + serviceKey) // Service role key
//                .defaultHeader("Content-Type", "application/json")
//                .build();
//        this.profileRepository = profileRepository;
//    }
//    @Override
//    @Transactional
//    public String signUp(UserRequestDto userRequestDto) {
//        try {
//            Map<String, Object> response = webClient.post()
//                    .uri("/signup")
//                    .header("Prefer", "return=minimal") // Required for custom redirect
//                    .bodyValue(Map.of(
//                            "email", userRequestDto.getEmail(),
//                            "password", userRequestDto.getPassword(),
//                            "options", Map.of(
//                                    "data", Map.of(
//                                            "username", userRequestDto.getUsername(),
//                                            "studentId", userRequestDto.getStudentId()
//                                    ),
//                                    // Must be in Supabase → Authentication → Redirect URLs
//                                    "emailRedirectTo", "https://orbi-uit.vercel.app"
//                            )
//                    ))
//                    .retrieve()
//                    .onStatus(status -> !status.is2xxSuccessful(), clientResponse ->
//                            clientResponse.bodyToMono(String.class)
//                                    .map(body -> new RuntimeException("Supabase error: " + body))
//                    )
//                    .bodyToMono(Map.class)
//                    .block();
//
//            System.out.println("Supabase response: " + response);
//
//            if (response == null || !response.containsKey("id")) {
//                return "Sign-up failed: no user ID returned";
//            }
//
//            // Save user to local DB
//            User user = new User();
//            user.setId(UUID.fromString((String) response.get("id")));
//            user.setUsername(userRequestDto.getUsername());
//            user.setStudentId(userRequestDto.getStudentId());
//            user.setCreatedAt(LocalDateTime.now());
//            userRepository.save(user);
//
//            return "Sign-up successful! Please check your email to confirm.";
//
//        } catch (Exception e) {
//            e.printStackTrace();
//            return "Sign-up failed: " + e.getMessage();
//        }
//    }
//    @Override
//    @Transactional(readOnly = true)
//    public ApiResponse login(UserLoginRequestDto userLoginRequestDto) {
//        try {
//            Map<String, Object> requestBody = Map.of(
//                    "email", userLoginRequestDto.getEmail(),
//                    "password", userLoginRequestDto.getPassword()
//            );
//
//            Map<String, Object> response = webClient.post()
//                    .uri(uriBuilder -> uriBuilder
//                            .path("/token")
//                            .queryParam("grant_type", "password")
//                            .build())
//                    .bodyValue(requestBody)
//                    .retrieve()
//                    .bodyToMono(Map.class)
//                    .block();
//
//            if (response == null || !response.containsKey("access_token")) {
//                return ApiResponse.builder()
//                        .success(0)
//                        .code(401)
//                        .message("Login failed: Invalid credentials")
//                        .build();
//            }
//
//            Map<String, Object> user = (Map<String, Object>) response.get("user");
//            String userId = user != null ? (String) user.get("id") : null;
//
//            String role = userRepository.findById(UUID.fromString(userId))
//                    .map(u -> u.getRole())
//                    .orElse("USER");
//
//            Map<String, Object> data = Map.of(
//                    "accessToken", response.get("access_token"),
//                    "refreshToken", response.get("refresh_token"),
//                    "userId", userId,
//                    "role", role
//            );
//
//            return ApiResponse.builder()
//                    .success(1)
//                    .code(200)
//                    .data(data)
//                    .message("Login successful")
//                    .build();
//
//        } catch (WebClientResponseException.BadRequest e) {
//            return ApiResponse.builder()
//                    .success(0)
//                    .code(400)
//                    .message("Login failed: " + e.getResponseBodyAsString())
//                    .build();
//        } catch (Exception e) {
//            return ApiResponse.builder()
//                    .success(0)
//                    .code(500)
//                    .message("Login failed: " + e.getMessage())
//                    .build();
//        }
//    }

//    @Override
//    public Mono<String> signUp(UserRequestDto userRequestDto) {
//
//        return webClient.post()
//                .uri("/auth/v1/signup")
//                .header("Prefer", "return=minimal")
//                .bodyValue(Map.of(
//                        "email", userRequestDto.getEmail(),
//                        "password", userRequestDto.getPassword(),
//                        "options", Map.of(
//                                "data", Map.of(
//                                        "username", userRequestDto.getUsername(),
//                                        "studentId", userRequestDto.getStudentId()
//                                ),
//                                "emailRedirectTo", "https://orbi-uit.vercel.app"
//                        )
//                ))
//                .retrieve()
//                .onStatus(status -> !status.is2xxSuccessful(),
//                        clientResponse -> clientResponse.bodyToMono(String.class)
//                                .map(body -> new RuntimeException("Supabase error: " + body))
//                )
//                .bodyToMono(Map.class)
//                .flatMap(response -> {
//                    if (response == null || !response.containsKey("id")) {
//                        return Mono.just("Sign-up failed: no user ID returned");
//                    }
//
//                    // Save user to local DB (blocking JPA call on boundedElastic)
//                    User user = new User();
//                    user.setId(UUID.fromString((String) response.get("id")));
//                    user.setUsername(userRequestDto.getUsername());
//                    user.setStudentId(userRequestDto.getStudentId());
//                    user.setCreatedAt(LocalDateTime.now());
//
//                    return Mono.fromCallable(() -> userRepository.save(user))
//                            .subscribeOn(Schedulers.boundedElastic())
//                            .then(Mono.just("Sign-up successful! Please check your email to confirm."));
//                })
//                .onErrorResume(e -> {
//                    e.printStackTrace();
//                    return Mono.just("Sign-up failed: " + e.getMessage());
//                });
//    }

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
                        "emailRedirectTo", "https://orbi-uit.vercel.app"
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

                    // Reactive DB save with boundedElastic thread
                    return Mono.fromCallable(() -> {
                                User user = new User();
                                user.setId(UUID.fromString((String) response.get("id")));
                                user.setUsername(userRequestDto.getUsername());
                                user.setStudentId(userRequestDto.getStudentId());
                                user.setCreatedAt(LocalDateTime.now());
                                return userRepository.save(user); // blocking call, safe with boundedElastic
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
    @Transactional(readOnly = true)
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

                    // STEP 2: Fetch user details from Supabase Auth
                    return webClient.get()
                            .uri("/auth/v1/user")
                            .header("Authorization", "Bearer " + accessToken)
                            .retrieve()
                            .bodyToMono(Map.class)
                            .flatMap(userResponse -> {
                                String userId = (String) userResponse.get("id");

                                // ✅ Database operations သာ elastic scheduler သုံးပြီး connection pooling နည်းစနစ်ဖြင့် optimize လုပ်မယ်
                                return Mono.fromCallable(() -> {
                                    Optional<User> existingUser = userRepository.findById(UUID.fromString(userId));

                                    User user = existingUser.orElseGet(() -> {
                                        User newUser = new User();
                                        newUser.setId(UUID.fromString(userId));
                                        newUser.setStudentId(UUID.randomUUID().toString().substring(0, 8));
                                        newUser.setUsername((String) userResponse.get("email"));
                                        newUser.setRole("USER");
                                        return userRepository.saveAndFlush(newUser); // ✅ save() နေရာမှာ saveAndFlush() သုံးပြီး connection ကို auto-close
                                    });

                                    // ✅ အရေးကြီး - Hibernate session / EntityManager clear to release DB connection
                                    userRepository.flush();

                                    Map<String, Object> data = Map.of(
                                            "accessToken", accessToken,
                                            "refreshToken", tokenResponse.get("refresh_token"),
                                            "userId", user.getId().toString(),
                                            "role", user.getRole()
                                    );

                                    return LoginApiResponse.builder()
                                            .success(1)
                                            .code(200)
                                            .data(data)
                                            .message("Login successful")
                                            .build();
                                }).subscribeOn(Schedulers.boundedElastic()); // ✅ DB calls ကို separate thread pool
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


//    @Override
//    @Transactional(readOnly = true)
//    public Mono<LoginApiResponse> login(UserLoginRequestDto userLoginRequestDto) {
//        Map<String, Object> requestBody = Map.of(
//                "email", userLoginRequestDto.getEmail(),
//                "password", userLoginRequestDto.getPassword()
//        );
//
//        return webClient.post()
//                .uri(uriBuilder -> uriBuilder
//                        .path("/auth/v1/token")
//                        .queryParam("grant_type", "password")
//                        .build())
//                .header("apikey", serviceKey)
//                .bodyValue(requestBody)
//                .retrieve()
//                .bodyToMono(Map.class)
//                .flatMap(tokenResponse -> {
//                    if (tokenResponse == null || !tokenResponse.containsKey("access_token")) {
//                        return Mono.just(LoginApiResponse.builder()
//                                .success(0)
//                                .code(401)
//                                .message("Invalid email or password")
//                                .build());
//                    }
//
//                    String accessToken = (String) tokenResponse.get("access_token");
//
//                    // STEP 2: Fetch user details from Supabase
//                    return webClient.get()
//                            .uri("/auth/v1/user")
//                            .header("Authorization", "Bearer " + accessToken)
//                            .retrieve()
//                            .bodyToMono(Map.class)
//                            .flatMap(userResponse -> {
//                                String userId = (String) userResponse.get("id");
//
//                                return Mono.fromCallable(() -> {
//                                    Optional<User> existingUser = userRepository.findById(UUID.fromString(userId));
//
//                                    User user = existingUser.orElseGet(() -> {
//                                        // Create new user in public.users if missing
//                                        User newUser = new User();
//                                        newUser.setId(UUID.fromString(userId));
//                                        newUser.setStudentId(UUID.randomUUID().toString().substring(0, 8));
//                                        newUser.setUsername((String) userResponse.get("email"));
//                                        newUser.setRole("USER");
//                                        return userRepository.save(newUser);
//                                    });
//
//                                    Map<String, Object> data = Map.of(
//                                            "accessToken", accessToken,
//                                            "refreshToken", tokenResponse.get("refresh_token"),
//                                            "userId", user.getId().toString(),
//                                            "role", user.getRole()
//                                    );
//
//                                    return LoginApiResponse.builder()
//                                            .success(1)
//                                            .code(200)
//                                            .data(data)
//                                            .message("Login successful")
//                                            .build();
//                                }).subscribeOn(Schedulers.boundedElastic());
//                            });
//                })
//                .onErrorResume(WebClientResponseException.class, e ->
//                        Mono.just(LoginApiResponse.builder()
//                                .success(0)
//                                .code(e.getStatusCode().value())
//                                .message("Login failed: " + e.getResponseBodyAsString())
//                                .build()))
//                .onErrorResume(e ->
//                        Mono.just(LoginApiResponse.builder()
//                                .success(0)
//                                .code(500)
//                                .message("Internal server error: " + e.getMessage())
//                                .build()));
//    }

    
//    @Override
//    @Transactional
//    public boolean checkUserExists(String email) {
//        try {
//            String url = "https://fufvzfmeoxomrcpscccm.supabase.co/auth/v1/admin/users";
//
//            Map<String, Object> response = webClient.get()
//                    .uri(url)
//                    .header("apikey", serviceKey)  // ✅ Now works fine
//                    .header("Authorization", "Bearer " + serviceKey)
//                    .retrieve()
//                    .bodyToMono(Map.class)
//                    .block();
//
//            if (response == null || !response.containsKey("users")) {
//                return false;
//            }
//
//            List<Map<String, Object>> users = (List<Map<String, Object>>) response.get("users");
//
//            return users.stream()
//                    .anyMatch(user -> email.equalsIgnoreCase((String) user.get("email")));
//        } catch (Exception e) {
//            e.printStackTrace();
//            return false;
//        }
//    }
    
    // Update user password in Supabase Auth
//    @Override
//    @Transactional
//    public boolean updatePassword(String email, String newPassword) {
//        try {
//            // Fetch user info by email
//            Map<String, Object> user = webClient.get()
//                    .uri(uriBuilder -> uriBuilder
//                            .path("/admin/users")
//                            .queryParam("email", email)
//                            .build())
//                    .retrieve()
//                    .bodyToMono(Map.class)
//                    .block();
//
//            if (user == null || user.get("users") == null) {
//                System.out.println("User not found in Supabase: " + email);
//                return false;
//            }
//
//            // Extract user ID from the response
//            List<Map<String, Object>> users = (List<Map<String, Object>>) user.get("users");
//            if (users.isEmpty()) {
//                System.out.println("No user found with email: " + email);
//                return false;
//            }
//            String userId = (String) users.get(0).get("id");
//
//            // Update password using the correct endpoint
//            Map<String, String> body = Map.of("password", newPassword);
//
//            webClient.put()
//                    .uri("/admin/users/" + userId)
//                    .bodyValue(body)
//                    .retrieve()
//                    .bodyToMono(Void.class)
//                    .block();
//
//            return true;
//
//        } catch (Exception e) {
//            e.printStackTrace();
//            return false;
//        }
//    }
//    

    @Override
    public Mono<Boolean> checkUserExists(String email) {
        return serviceClient.get()
                .uri("/admin/users")  // base URL is already in the WebClient
                .retrieve()
                .bodyToMono(Map.class)
                .map(response -> {
                    if (response == null || !response.containsKey("users")) return false;
                    List<Map<String, Object>> users = (List<Map<String, Object>>) response.get("users");
                    return users.stream()
                            .anyMatch(user -> email.equalsIgnoreCase((String) user.get("email")));
                })
                .onErrorReturn(false);
    }

    @Override
    public Mono<Boolean> updatePassword(String email, String newPassword) {
        // First, check if the user exists
        return checkUserExists(email)
                .flatMap(exists -> {
                    if (!exists) {
                        return Mono.just(false); // User not found
                    }

                    // Fetch user info by email
                    return serviceClient.get()
                            .uri(uriBuilder -> uriBuilder
                                    .path("/admin/users")
                                    .queryParam("email", email)
                                    .build())
                            .retrieve()
                            .bodyToMono(Map.class)
                            .flatMap(userResp -> {
                                List<Map<String, Object>> users = (List<Map<String, Object>>) userResp.get("users");
                                if (users.isEmpty()) return Mono.just(false);

                                String userId = (String) users.get(0).get("id");

                                Map<String, String> body = Map.of("password", newPassword);

                                // Update password
                                return serviceClient.put()
                                        .uri("/admin/users/" + userId)
                                        .bodyValue(body)
                                        .retrieve()
                                        .bodyToMono(Void.class)
                                        .map(v -> true)
                                        .onErrorReturn(false);
                            });
                })
                .onErrorReturn(false);
    }


//    @Override
//    @Transactional(readOnly = true)
//    public List<Map<String, Object>> getAllUsersWithStudentId() {
//        // Call Supabase Admin API
//        Map<String, Object> response = webClient.get()
//                .uri("/admin/users")
//                .retrieve()
//                .bodyToMono(Map.class)   // ✅ Expect JSON object, not List
//                .block();
//
//        // Extract "users" array from Supabase response
//        List<Map<String, Object>> authUsers = new ArrayList<>();
//        if (response != null && response.containsKey("users")) {
//            authUsers = (List<Map<String, Object>>) response.get("users");
//        }
//
//        // Prepare final wrapped data list
//        List<Map<String, Object>> dataList = new ArrayList<>();
//
//        for (Map<String, Object> authUser : authUsers) {
//            String uuid = (String) authUser.get("id"); // Supabase user ID
//            String studentId = null;
//            String name = null;
//            String is_admin = "USER";
//            String avatar_url = null;
//            
//
//            try {
//                // Fetch studentId from local DB using Supabase UUID
//                Optional<User> dbUser = userRepository.findById(UUID.fromString(uuid));
//                Optional<Profile> dbProfile = profileRepository.findByUserId(UUID.fromString(uuid));
//                if (dbUser.isPresent() || dbProfile.isPresent()) {
//                    studentId = dbUser.get().getStudentId();
//                    name = dbUser.get().getUsername();
//                    is_admin = dbUser.get().getRole();
//                }
//            } catch (Exception e) {
//                e.printStackTrace();
//            }
//
//            // ✅ Add studentId into user object
//            Map<String, Object> userMap = new HashMap<>(authUser);
//            userMap.put("studentId", studentId);
//            userMap.put("userName", name);
//            userMap.put("isAdmin", is_admin);
//
//            // ✅ Create wrapper with "aud" and "users"
//            Map<String, Object> wrapper = new HashMap<>();
//            wrapper.put("aud", "authenticated");
//            wrapper.put("users", List.of(userMap));  // Single user inside list
//
//            dataList.add(wrapper);
//        }
//
//        return dataList;
//    }

    @Override
    @Transactional(readOnly = true)
    public Mono<List<Map<String, Object>>> getAllUsersWithStudentId() {
        return serviceClient.get()
                .uri("/admin/users")
                .retrieve()
                .bodyToMono(Map.class)
                .flatMapMany(response -> {
                    List<Map<String, Object>> authUsers = (response != null && response.containsKey("users"))
                            ? (List<Map<String, Object>>) response.get("users")
                            : new ArrayList<>();
                    return Flux.fromIterable(authUsers);
                })
                .flatMap(authUser -> {
                    String uuid = (String) authUser.get("id");
                    return Mono.fromCallable(() -> {
                        String studentId = null;
                        String name = null;
                        String isAdmin = "USER";

                        try {
                            Optional<User> dbUser = userRepository.findById(UUID.fromString(uuid));
                            Optional<Profile> dbProfile = profileRepository.findByUserId(UUID.fromString(uuid));
                            if (dbUser.isPresent() || dbProfile.isPresent()) {
                                studentId = dbUser.get().getStudentId();
                                name = dbUser.get().getUsername();
                                isAdmin = dbUser.get().getRole();
                            }
                        } catch (Exception e) {
                            e.printStackTrace();
                        }

                        Map<String, Object> userMap = new HashMap<>(authUser);
                        userMap.put("studentId", studentId);
                        userMap.put("userName", name);
                        userMap.put("isAdmin", isAdmin);

                        Map<String, Object> wrapper = new HashMap<>();
                        wrapper.put("aud", "authenticated");
                        wrapper.put("users", List.of(userMap));

                        return wrapper;
                    }).subscribeOn(Schedulers.boundedElastic());
                })
                .collectList();
    }

    @Override
    @Transactional
    public ApiResponse banUserForReadOnly(UserRequestDto userRequestDto) {
        User user = userRepository.findById(UUID.fromString(userRequestDto.getId()))
                .orElseThrow(() -> new RuntimeException("User not found"));

        int banDays = userRequestDto.getBanDuration(); // e.g., 7 days
        LocalDateTime banEndTime = LocalDateTime.now().plusDays(banDays);

        user.setStatus("Banned");           // use setter
        user.setBanEndTime(banEndTime);     // matches LocalDateTime type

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
