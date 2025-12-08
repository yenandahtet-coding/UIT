package com.example.server.Service.Impl;

import com.example.server.Config.ApiResponse;
import com.example.server.Model.Post;
import com.example.server.Model.Reaction;
import com.example.server.Model.User;
import com.example.server.Repository.PostRepository;
import com.example.server.Repository.ReactionRepository;
import com.example.server.Repository.UserRepository;
import com.example.server.Service.CheckBanService;
import com.example.server.Service.NotificationService;
import com.example.server.Service.ReactionService;
import com.example.server.dto.Request.ReactionRequestDto;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.ZonedDateTime;
import java.util.*;

@Service
@Transactional
@RequiredArgsConstructor
public class ReactionServiceImpl implements ReactionService {

    private final ReactionRepository reactionRepository;
    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final NotificationService notificationService;
    private final CheckBanService checkBanService;

    // give reaction to post (C)
//    @Override
//    public ApiResponse setReaction(ReactionRequestDto reactionRequestDto) {
//        ZonedDateTime now = ZonedDateTime.now();
//        String notificationType = "reaction";
//        
//        User user = userRepository.findById(UUID.fromString(reactionRequestDto.getUserId()))
//                .orElseThrow(() -> new EntityNotFoundException("User not found"));
//
//        ApiResponse banResponse = checkBanService.checkUserStatus(user);
//        if (banResponse != null) {
//            return banResponse;
//        }
//
//        Post post = postRepository.findById(reactionRequestDto.getPostId())
//                .orElseThrow(() -> new EntityNotFoundException("Post not found"));
//
//        Reaction reaction = new Reaction();
//        reaction.setUser(user);
//        reaction.setPost(post);
//        reaction.setReactionType(reactionRequestDto.getReaction());
//        reaction.setCreatedAt(now.toOffsetDateTime());
//        reactionRepository.save(reaction);
//
//        notificationService.notifyPostOwner(user, post, notificationType);
//        
//        Map<String, Object> responseData = new HashMap<>();
//        responseData.put("post_id", reaction.getPost().getId());
//        responseData.put("user_id", reaction.getUser().getId());
//        responseData.put("reaction_type", reaction.getReactionType());
//        responseData.put("created_at", reaction.getCreatedAt());
//
//        return ApiResponse.builder()
//                .success(1)
//                .code(HttpStatus.CREATED.value())
//                .data(responseData)
//                .message("React to a post")
//                .build();
//    }
    @Override
    public ApiResponse setReaction(ReactionRequestDto reactionRequestDto) {
        ZonedDateTime now = ZonedDateTime.now();
        String notificationType = "reaction";

        // 1️⃣ Fetch user + post in single queries (single connection each)
        UUID userId = UUID.fromString(reactionRequestDto.getUserId());
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));

        ApiResponse banResponse = checkBanService.checkUserStatus(user);
        if (banResponse != null) return banResponse;

        Post post = postRepository.findById(reactionRequestDto.getPostId())
                .orElseThrow(() -> new EntityNotFoundException("Post not found"));

        // 2️⃣ Check if reaction exists (optional: update instead of duplicate)
        Optional<Reaction> existingReaction = reactionRepository
                .findByPostIdAndUserId(post.getId(), user.getId());

        Reaction reaction = existingReaction.orElseGet(Reaction::new);
        reaction.setUser(user);
        reaction.setPost(post);
        reaction.setReactionType(reactionRequestDto.getReaction());
        reaction.setCreatedAt(now.toOffsetDateTime());

        // 3️⃣ Save reaction (single transaction, connection reused)
        reactionRepository.save(reaction);

        // 4️⃣ Notify post owner (optional async, can reduce connection load)
        notificationService.notifyPostOwner(user, post, notificationType);

        // 5️⃣ Prepare response (no extra DB call)
        Map<String, Object> responseData = new HashMap<>();
        responseData.put("post_id", post.getId());
        responseData.put("user_id", user.getId());
        responseData.put("reaction_type", reaction.getReactionType());
        responseData.put("created_at", reaction.getCreatedAt());

        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.CREATED.value())
                .data(responseData)
                .message("React to a post")
                .build();
    }

    
    // get all reactions (R)
    @Override
    @Transactional(readOnly = true)
    public ApiResponse getAllReaction() {
        List<Reaction> reactions = reactionRepository.findAll();
        List<Map<String, Object>> responseDataList = new ArrayList<>();

        for (Reaction reaction : reactions) {
            Map<String, Object> responseData = new HashMap<>();
            responseData.put("post_id", reaction.getPost().getId());
            responseData.put("user_id", reaction.getUser().getId());
            responseData.put("reaction_type", reaction.getReactionType());
            responseData.put("created_at", reaction.getCreatedAt());
            responseDataList.add(responseData);
        }

        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.OK.value())
                .data(responseDataList)
                .message("All reactions data fetched successfully")
                .build();
    }

    // delete reaction (D)
    @Override
    public ApiResponse deleteReaction(final Long postId, final String userId) {

        ApiResponse banResponse = checkBanService.checkBanUser(UUID.fromString(userId));
        if (banResponse != null) {
            return banResponse;
        }
        
        Reaction checkReaction = reactionRepository.findByPostIdAndUserId(postId, UUID.fromString(userId))
                .orElse(null);
        if (checkReaction == null) {
            return ApiResponse.builder()
                    .success(0)
                    .code(HttpStatus.NO_CONTENT.value())
                    .data(null)
                    .message("Reaction not found")
                    .build();
        }
        
        Map<String, Object> responseData = new HashMap<>();
        responseData.put("post_id", postId);
        responseData.put("user_id", userId);
        responseData.put("reaction_type", checkReaction.getReactionType());
        responseData.put("created_at", checkReaction.getCreatedAt());
        
        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.CREATED.value())
                .data(responseData)
                .message("Delete reaction successfully done.")
                .build();
    }
}