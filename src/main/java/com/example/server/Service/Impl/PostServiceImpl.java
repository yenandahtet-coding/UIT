package com.example.server.Service.Impl;

import com.example.server.Config.ApiResponse;
import com.example.server.Model.*;
import com.example.server.Repository.*;
import com.example.server.Service.CheckBanService;
import com.example.server.Service.NotificationService;
import com.example.server.Service.PostService;
import com.example.server.dto.Request.PostRequestDto;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZonedDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
@RequiredArgsConstructor
public class PostServiceImpl implements PostService {

    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final ReactionRepository reactionRepository;
    private final CommentRepository commentRepository;
    private final NotificationService notificationService;
    private final CheckBanService checkBanService;
    
    @Override
    public ApiResponse createPost(PostRequestDto postRequestDto) {
        ZonedDateTime now = ZonedDateTime.now();

        // Find user once
        User user = userRepository.findById(UUID.fromString(postRequestDto.getId()))
                .orElseThrow(() -> new EntityNotFoundException("User profile not found"));

        // Check ban status
        ApiResponse banResponse = checkBanService.checkUserStatus(user);
        if (banResponse != null) {
            return banResponse; // User is banned → stop here
        }

        // Create post
        Post post = new Post();
        post.setContent(postRequestDto.getContent());
        post.setCreatedAt(now.toOffsetDateTime());
        post.setSharedPost(null);
        post.setVisibility(postRequestDto.getVisibility() != null ? postRequestDto.getVisibility() : "all");
        post.setImageUrl(postRequestDto.getImageUrl() != null ? postRequestDto.getImageUrl() : "");
        post.setUser(user);

        // If news & events, set pending and notify admin
        if ("news & events".equals(post.getVisibility())) {
            post.setPostStatus("pending");

            // Only fetch admin once
            userRepository.findByRole("ADMIN").ifPresent(admin ->
                    notificationService.notifyAdmin(admin, post, user)
            );
        }

        // Save post (single DB transaction)
        postRepository.save(post);

        //  Notify users (optional: can optimize by streaming or async to reduce blocking)
        List<User> allUsers = userRepository.findAll(); // Ideally limit columns to id/email only
        notificationService.notifyAllUsersExceptAuthor(user, post, allUsers);

        // Prepare response
        Map<String, Object> responseData = Map.of(
                "user_id", user.getId(),
                "post_id", post.getId(),
                "content", post.getContent(),
                "image_url", post.getImageUrl(),
                "created_at", post.getCreatedAt(),
                "visibility", post.getVisibility()
        );

        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.CREATED.value())
                .data(responseData)
                .message("Post created successfully")
                .build();
    }


    @Override
    @Transactional(readOnly = true)
    public ApiResponse getAllPosts() {
        // Fetch posts normally
        List<Post> posts = postRepository.findAllWithUser();

        // Pass them to the helper to get reactions/comments efficiently
        return fetchPostsWithData(posts);
    }

    // will display in relateed tag like (news & events, lost & found, job portal(By Admin))
    @Override
    @Transactional(readOnly = true)
    public ApiResponse fetchPostTag(final String postType) {
        // Fetch posts by tag
        List<Post> posts = postRepository.findByVisibility(postType);

        // Use the EXACT SAME efficient logic as getAllPosts
        return fetchPostsWithData(posts);
    }

    // This contains the "Good Logic" from your original getAllPosts
    private ApiResponse fetchPostsWithData(List<Post> posts) {
        if (posts.isEmpty()) {
            return ApiResponse.builder()
                    .success(1)
                    .code(HttpStatus.OK.value())
                    .data(Collections.emptyList())
                    .message("No posts found")
                    .build();
        }

        // --- BATCH FETCHING START (Prevents "Max Client Reached") ---
        // Get all IDs
        List<Long> postIds = posts.stream().map(Post::getId).toList();

        // Fetch all reactions in ONE query
        List<Reaction> allReactions = reactionRepository.findByPostIdIn(postIds);

        // Fetch all comments in ONE query
        List<Comment> allComments = commentRepository.findByPostIdIn(postIds);

        // Map them in memory
        Map<Long, List<Reaction>> reactionsByPost = allReactions.stream()
                .collect(Collectors.groupingBy(r -> r.getPost().getId()));

        Map<Long, List<Comment>> commentsByPost = allComments.stream()
                .collect(Collectors.groupingBy(c -> c.getPost().getId()));

        // --- PROCESSING RESPONSE ---

        List<Map<String, Object>> responseDataList = new ArrayList<>();

        for (Post post : posts) {
            Map<String, Object> responseData = new HashMap<>();
            responseData.put("id", post.getId());
            responseData.put("user_id", post.getUser().getId());
            responseData.put("username", post.getUser().getUsername());
            responseData.put("content", post.getContent());
            responseData.put("image_url", post.getImageUrl());
            responseData.put("created_at", post.getCreatedAt());
            responseData.put("visibility", post.getVisibility());
            responseData.put("postStatus", post.getPostStatus());
            responseData.put("uploaded_at", post.getUploadedAt());
            responseData.put("shared_post_id", post.getSharedPost());

            // Reactions (Safe Map Get)
            List<Reaction> reactions = reactionsByPost.getOrDefault(post.getId(), Collections.emptyList());
            List<Map<String, Object>> reactionList = reactions.stream().map(r -> {
                Map<String, Object> map = new HashMap<>();
                map.put("id", r.getId());
                map.put("type", r.getReactionType());
                map.put("user_id", r.getUser().getId());
                return map;
            }).toList();
            responseData.put("reactions", reactionList);

            // Comments (Safe Map Get)
            List<Comment> comments = commentsByPost.getOrDefault(post.getId(), Collections.emptyList());
            List<Map<String, Object>> commentList = comments.stream().map(c -> {
                Map<String, Object> map = new HashMap<>();
                map.put("id", c.getId());
                map.put("text", c.getCommentText());
                map.put("user_id", c.getUser().getId());
                map.put("username", c.getUser().getUsername());
                map.put("created_at", c.getCreatedAt());
                map.put("comment_on", c.getCommentOn());
                return map;
            }).toList();
            responseData.put("comments", commentList);

            responseDataList.add(responseData);
        }

        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.OK.value())
                .data(responseDataList)
                .message("Posts fetched successfully")
                .build();
    }

    @Override
    public ApiResponse sharedPost(PostRequestDto postRequestDto) {
        ZonedDateTime now = ZonedDateTime.now();

        // Fetch user and original post once (single connection each)
        User user = userRepository.findById(UUID.fromString(postRequestDto.getId()))
                .orElseThrow(() -> new EntityNotFoundException("User profile not found"));

        Post originalPost = postRepository.findById(postRequestDto.getSharedPostId())
                .orElseThrow(() -> new EntityNotFoundException("Shared post not found"));

        // Check ban status
        ApiResponse banResponse = checkBanService.checkUserStatus(user);
        if (banResponse != null) {
            return banResponse;
        }

        // Create shared post
        Post sharedPost = new Post();
        sharedPost.setUser(user);
        sharedPost.setContent(postRequestDto.getContent());
        sharedPost.setCreatedAt(now.toOffsetDateTime());
        sharedPost.setUploadedAt(now.toOffsetDateTime());
        sharedPost.setVisibility(postRequestDto.getVisibility() != null ? postRequestDto.getVisibility() : "all");
        sharedPost.setImageUrl(postRequestDto.getImageUrl() != null ? postRequestDto.getImageUrl() : "");
        sharedPost.setSharedPost(originalPost);

        // Save post in a single transaction
        postRepository.save(sharedPost);

        // Prepare response
        Map<String, Object> responseData = new HashMap<>();
        responseData.put("user_id", user.getId());
        responseData.put("post_id", sharedPost.getId());
        responseData.put("content", sharedPost.getContent());
        responseData.put("created_at", sharedPost.getCreatedAt());
        responseData.put("uploaded_at", sharedPost.getUploadedAt());
        responseData.put("visibility", sharedPost.getVisibility());
        responseData.put("image_url", sharedPost.getImageUrl());
        responseData.put("shared_post_id", originalPost.getId());

        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.CREATED.value())
                .data(responseData)
                .message("Post sharing is successfully done.")
                .build();
    }

    
    @Override
    public ApiResponse updatedPosts(PostRequestDto postRequestDto) {
        ZonedDateTime now = ZonedDateTime.now();

        //  Check if user is banned (single fetch)
        ApiResponse banResponse = checkBanService.checkBanUser(UUID.fromString(postRequestDto.getId()));
        if (banResponse != null) {
            return banResponse;
        }

        // Fetch post with userId to ensure user owns the post
        Post post = postRepository.findByIdAndUserId(
                postRequestDto.getPostId(),
                UUID.fromString(postRequestDto.getId())
        ).orElseThrow(() -> new EntityNotFoundException("You are not allowed to update this post!"));

        //  Update post fields
        post.setContent(postRequestDto.getContent());
        post.setVisibility(
                postRequestDto.getVisibility() != null
                        ? postRequestDto.getVisibility()
                        : post.getVisibility()
        );
        post.setImageUrl(postRequestDto.getImageUrl());
        post.setUploadedAt(now.toOffsetDateTime());

        //  Save updated post (single transaction)
        postRepository.save(post);

        //  Prepare response
        Map<String, Object> responseData = new HashMap<>();
        responseData.put("post_id", post.getId());
        responseData.put("user_id", post.getUser().getId());
        responseData.put("content", post.getContent());
        responseData.put("visibility", post.getVisibility());
        responseData.put("image_url", post.getImageUrl());
        responseData.put("uploaded_at", post.getUploadedAt());

        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.OK.value())
                .data(responseData)
                .message("Post updated successfully!")
                .build();
    }

    
    @Override
    public ApiResponse deletePosts(final String userId, final Long postId) {

        //  Check if user is banned (single fetch)
        ApiResponse banResponse = checkBanService.checkBanUser(UUID.fromString(userId));
        if (banResponse != null) {
            return banResponse;
        }

        //  Fetch post with userId to ensure user owns the post
        Post post = postRepository.findByIdAndUserId(postId, UUID.fromString(userId))
                .orElseThrow(() -> new EntityNotFoundException("You are not allowed to delete this post."));

        // Delete post (single transaction)
        postRepository.delete(post);

        // Prepare response
        Map<String, Object> responseData = new HashMap<>();
        responseData.put("userId", userId);
        responseData.put("postId", postId);

        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.OK.value())
                .data(responseData)
                .message("Delete post successfully")
                .build();
    }

    
    // delete post by admin (D)
    @Override
    public ApiResponse deletePostsAdmin(final Long postId) {
        Post searchPost_Id = postRepository.findById(postId)
                .orElseThrow(() -> new EntityNotFoundException("There is no post with related id"));
        
        postRepository.delete(searchPost_Id);
        
        Map<String, Object> responseData = new HashMap<>();
        responseData.put("postId", postId);
        
        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.OK.value())
                .message("Deleting post(" + postId + ") by admin is successfully done!!")
                .data(responseData)
                .build();
    }
    
    // select and show admin pending posts to approve 
    @Override
    @Transactional(readOnly = true)
    public ApiResponse getAllPendingPosts() {
        // Fetch posts
        List<Post> pendingPosts = postRepository.findByPostStatus("pending");

        // ⚠️ FIX: Do NOT return entity list directly. It causes Lazy Loading issues.
        // Map it to simple data manually.
        List<Map<String, Object>> mappedPosts = pendingPosts.stream().map(post -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", post.getId());
            map.put("content", post.getContent());
            map.put("user_id", post.getUser().getId());
            map.put("created_at", post.getCreatedAt());
            return map;
        }).toList();

        Map<String, Object> responseData = new HashMap<>();
        responseData.put("pendingPosts", mappedPosts);

        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.OK.value())
                .message("Fetched all pending posts successfully!")
                .data(responseData)
                .build();
    }
    
    // approve the posts for news & events
    @Override
    public ApiResponse approvePosts(final Long postId) {
        // Update post_status to "finished"
        int updatedRows = postRepository.updatePostStatus(postId, "finished");

        if (updatedRows == 0) {
            // If no post was updated, means post not found
            return ApiResponse.builder()
                    .success(0)
                    .code(HttpStatus.NOT_FOUND.value())
                    .message("Post with ID " + postId + " not found!")
                    .data(null)
                    .build();
        }

        // Success response
        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.OK.value())
                .message("Approving post(" + postId + ") by admin is successfully done!!")
                .data("Post status updated to 'finished'")
                .build();
    }
}
