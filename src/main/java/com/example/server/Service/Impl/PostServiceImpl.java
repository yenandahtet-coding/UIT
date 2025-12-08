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
    
    // create post (C)
//    @Override
//    public ApiResponse createPost(PostRequestDto postRequestDto) {
//        ZonedDateTime now = ZonedDateTime.now();
//
//        User user = userRepository.findById(UUID.fromString(postRequestDto.getId()))
//                .orElseThrow(() -> new EntityNotFoundException("User profile not found"));
//
//        ApiResponse banResponse = checkBanService.checkUserStatus(user);
//        if (banResponse != null) {
//            return banResponse; // User is banned → stop here
//        }
//
//        Post post = new Post();
//        post.setContent(postRequestDto.getContent());
//        post.setCreatedAt(now.toOffsetDateTime());
//        post.setSharedPost(null);
//        post.setVisibility(postRequestDto.getVisibility() != null ? postRequestDto.getVisibility() : "all");
//        if (Objects.equals(postRequestDto.getVisibility(), "news & events")) {
//            post.setPostStatus("pending");
//            User userRole = userRepository.findByRole("ADMIN")
//                    .orElseThrow(() -> new EntityNotFoundException("There is no role ADMIN"));
//            notificationService.notifyAdmin(userRole, post, user);
//        }
//        post.setImageUrl(postRequestDto.getImageUrl() != null ? postRequestDto.getImageUrl() : "");
//        post.setUser(user);
//        postRepository.save(post);
//
//        // notify all users except author
//        List<User> allUsers = userRepository.findAll();
//        notificationService.notifyAllUsersExceptAuthor(user, post, allUsers);
//
//        Map<String, Object> responseData = new HashMap<>();
//        responseData.put("user_id", user.getId());
//        responseData.put("post_id", post.getId());
//        responseData.put("content", post.getContent());
//        responseData.put("image_url", post.getImageUrl());
//        responseData.put("created_at", post.getCreatedAt());
//        responseData.put("visibility", post.getVisibility());
//
//        return ApiResponse.builder()
//                .success(1)
//                .code(HttpStatus.CREATED.value())
//                .data(responseData)
//                .message("Post created successfully")
//                .build();
//    }
    @Override
    public ApiResponse createPost(PostRequestDto postRequestDto) {
        ZonedDateTime now = ZonedDateTime.now();

        // 1. Find user once
        User user = userRepository.findById(UUID.fromString(postRequestDto.getId()))
                .orElseThrow(() -> new EntityNotFoundException("User profile not found"));

        // 2. Check ban status
        ApiResponse banResponse = checkBanService.checkUserStatus(user);
        if (banResponse != null) {
            return banResponse; // User is banned → stop here
        }

        // 3. Create post
        Post post = new Post();
        post.setContent(postRequestDto.getContent());
        post.setCreatedAt(now.toOffsetDateTime());
        post.setSharedPost(null);
        post.setVisibility(postRequestDto.getVisibility() != null ? postRequestDto.getVisibility() : "all");
        post.setImageUrl(postRequestDto.getImageUrl() != null ? postRequestDto.getImageUrl() : "");
        post.setUser(user);

        // 4. If news & events, set pending and notify admin
        if ("news & events".equals(post.getVisibility())) {
            post.setPostStatus("pending");

            // Only fetch admin once
            userRepository.findByRole("ADMIN").ifPresent(admin ->
                    notificationService.notifyAdmin(admin, post, user)
            );
        }

        // 5. Save post (single DB transaction)
        postRepository.save(post);

        // 6. Notify users (optional: can optimize by streaming or async to reduce blocking)
        List<User> allUsers = userRepository.findAll(); // Ideally limit columns to id/email only
        notificationService.notifyAllUsersExceptAuthor(user, post, allUsers);

        // 7. Prepare response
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

    
    // fetch all posts (R)
//    @Override
//    @Transactional(readOnly = true)
//    public ApiResponse getAllPosts() {
//        List<Post> posts = postRepository.findAll();
//        List<Map<String, Object>> responseDataList = new ArrayList<>();
//
//        for (Post post : posts) {
//            Map<String, Object> responseData = new HashMap<>();
//            responseData.put("id", post.getId());
//            responseData.put("user_id", post.getUser().getId());
//            responseData.put("content", post.getContent());
//            responseData.put("image_url", post.getImageUrl());
//            responseData.put("created_at", post.getCreatedAt());
//            responseData.put("visibility", post.getVisibility());
//            responseData.put("uploaded_at", post.getUploadedAt());
//            responseData.put("shared_post_id", post.getSharedPost());
//
//            // Reactions
//            var reactions = reactionRepository.findByPostId(post.getId());
//            List<Map<String, Object>> reactionList = new ArrayList<>();
//            for (var reaction : reactions) {
//                Map<String, Object> r = new HashMap<>();
//                r.put("id", reaction.getId());
//                r.put("type", reaction.getReactionType());
//                r.put("user_id", reaction.getUser().getId());
//                reactionList.add(r);
//            }
//            responseData.put("reactions", reactionList);
//
//            // Comments
//            var comments = commentRepository.findByPostId(post.getId());
//            List<Map<String, Object>> commentList = new ArrayList<>();
//            for (var comment : comments) {
//                Map<String, Object> c = new HashMap<>();
//                c.put("id", comment.getId());
//                c.put("text", comment.getCommentText());
//                c.put("user_id", comment.getUser().getId());
//                c.put("created_at", comment.getCreatedAt());
//                c.put("comment_on", comment.getCommentOn());
//                commentList.add(c);
//            }
//            responseData.put("comments", commentList);
//
//            responseDataList.add(responseData);
//        }
//
//        return ApiResponse.builder()
//                .success(1)
//                .code(HttpStatus.OK.value())
//                .data(responseDataList)
//                .message("All posts with reactions and comments fetched successfully")
//                .build();
//    }
    @Override
    @Transactional(readOnly = true)
    public ApiResponse getAllPosts() {
        // 1. Fetch all posts with user eagerly to avoid lazy-loading connections
        List<Post> posts = postRepository.findAllWithUser(); // Custom query with JOIN FETCH

        // 2. Fetch all reactions for all posts in one query
        List<Reaction> allReactions = reactionRepository.findByPostIdIn(
                posts.stream().map(Post::getId).toList()
        );

        // 3. Fetch all comments for all posts in one query
        List<Comment> allComments = commentRepository.findByPostIdIn(
                posts.stream().map(Post::getId).toList()
        );

        // 4. Map reactions by postId
        Map<Long, List<Reaction>> reactionsByPost = allReactions.stream()
                .collect(Collectors.groupingBy(r -> r.getPost().getId()));

        // 5. Map comments by postId
        Map<Long, List<Comment>> commentsByPost = allComments.stream()
                .collect(Collectors.groupingBy(c -> c.getPost().getId()));

        // 6. Prepare response
        List<Map<String, Object>> responseDataList = new ArrayList<>();

        for (Post post : posts) {
            Map<String, Object> responseData = new HashMap<>();
            responseData.put("id", post.getId());
            responseData.put("user_id", post.getUser().getId());
            responseData.put("content", post.getContent());
            responseData.put("image_url", post.getImageUrl());
            responseData.put("created_at", post.getCreatedAt());
            responseData.put("visibility", post.getVisibility());
            responseData.put("uploaded_at", post.getUploadedAt());
            responseData.put("shared_post_id", post.getSharedPost());

            // Reactions
            List<Reaction> reactions = reactionsByPost.getOrDefault(post.getId(), Collections.emptyList());
            List<Map<String, Object>> reactionList = reactions.stream().map(r -> {
                Map<String, Object> map = new HashMap<>();
                map.put("id", r.getId());
                map.put("type", r.getReactionType());
                map.put("user_id", r.getUser().getId());
                return map;
            }).toList();
            responseData.put("reactions", reactionList);

            // Comments
            List<Comment> comments = commentsByPost.getOrDefault(post.getId(), Collections.emptyList());
            List<Map<String, Object>> commentList = comments.stream().map(c -> {
                Map<String, Object> map = new HashMap<>();
                map.put("id", c.getId());
                map.put("text", c.getCommentText());
                map.put("user_id", c.getUser().getId());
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
                .message("All posts with reactions and comments fetched successfully")
                .build();
    }


    // will display in relateed tag like (news & events, lost & found, job portal(By Admin))
    @Override
    @Transactional(readOnly = true)
    public ApiResponse fetchPostTag(final String postType) {
        List<Post> posts = postRepository.findByVisibility(postType);
        List<Map<String, Object>> responseDataList = new ArrayList<>();

        for (Post post : posts) {
            Map<String, Object> responseData = new HashMap<>();
            responseData.put("id", post.getId());
            responseData.put("user_id", post.getUser().getId());
            responseData.put("content", post.getContent());
            responseData.put("image_url", post.getImageUrl());
            responseData.put("created_at", post.getCreatedAt());
            responseData.put("visibility", post.getVisibility());
            responseData.put("postStatus", post.getPostStatus());
            responseData.put("uploaded_at", post.getUploadedAt());
            responseData.put("shared_post_id", post.getSharedPost());

            // Reactions
            var reactions = reactionRepository.findByPostId(post.getId());
            List<Map<String, Object>> reactionList = new ArrayList<>();
            for (var reaction : reactions) {
                Map<String, Object> r = new HashMap<>();
                r.put("id", reaction.getId());
                r.put("type", reaction.getReactionType());
                r.put("user_id", reaction.getUser().getId());
                reactionList.add(r);
            }
            responseData.put("reactions", reactionList);

            // Comments
            var comments = commentRepository.findByPostId(post.getId());
            List<Map<String, Object>> commentList = new ArrayList<>();
            for (var comment : comments) {
                Map<String, Object> c = new HashMap<>();
                c.put("id", comment.getId());
                c.put("text", comment.getCommentText());
                c.put("user_id", comment.getUser().getId());
                c.put("created_at", comment.getCreatedAt());
                c.put("comment_on", comment.getCommentOn());
                commentList.add(c);
            }
            responseData.put("comments", commentList);

            responseDataList.add(responseData);
        }

        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.OK.value())
                .data(responseDataList)
                .message("Post with visibility tag are fetched successfully")
                .build();
    }
    
    // share the post (S)
//    @Override
//    public ApiResponse sharedPost(PostRequestDto postRequestDto) {
//        ZonedDateTime now = ZonedDateTime.now();
//        User user = userRepository.findById(UUID.fromString(postRequestDto.getId()))
//                .orElseThrow(() -> new EntityNotFoundException("User profile not found"));
//        Post originalPost = postRepository.findById(postRequestDto.getSharedPostId())
//                .orElseThrow(() -> new EntityNotFoundException("Shared post not found"));
//        
//        ApiResponse banResponse = checkBanService.checkUserStatus(user);
//        if (banResponse != null) {
//            return banResponse;
//        }
//        
//        Post sharedPost = new Post();
//        sharedPost.setUser(user);
//        sharedPost.setContent(postRequestDto.getContent());
//        sharedPost.setCreatedAt(now.toOffsetDateTime());
//        sharedPost.setVisibility(postRequestDto.getVisibility() != null ? postRequestDto.getVisibility() : "all");
//        sharedPost.setImageUrl(postRequestDto.getImageUrl() != null ? postRequestDto.getImageUrl() : "");
//        sharedPost.setUploadedAt(now.toOffsetDateTime());
//        
//        sharedPost.setSharedPost(originalPost);
//        postRepository.save(sharedPost);
//        
//        Map<String, Object> responseData = new HashMap<>();
//        responseData.put("user_id", user.getId());
//        responseData.put("post_id", originalPost.getId());
//        responseData.put("content", sharedPost.getContent());
//        responseData.put("created_at", sharedPost.getCreatedAt());
//        responseData.put("visibility", sharedPost.getVisibility());
//        responseData.put("image_url", sharedPost.getImageUrl());
//        responseData.put("uploaded_at", sharedPost.getUploadedAt());
//        responseData.put("shared_post_id", sharedPost.getSharedPost());
//        
//        return ApiResponse.builder()
//                .success(1)
//                .code(HttpStatus.CREATED.value())
//                .data(responseData)
//                .message("Post sharing is successfully done.")
//                .build();
//    }
    @Override
    public ApiResponse sharedPost(PostRequestDto postRequestDto) {
        ZonedDateTime now = ZonedDateTime.now();

        // 1️⃣ Fetch user and original post once (single connection each)
        User user = userRepository.findById(UUID.fromString(postRequestDto.getId()))
                .orElseThrow(() -> new EntityNotFoundException("User profile not found"));

        Post originalPost = postRepository.findById(postRequestDto.getSharedPostId())
                .orElseThrow(() -> new EntityNotFoundException("Shared post not found"));

        // 2️⃣ Check ban status
        ApiResponse banResponse = checkBanService.checkUserStatus(user);
        if (banResponse != null) {
            return banResponse;
        }

        // 3️⃣ Create shared post
        Post sharedPost = new Post();
        sharedPost.setUser(user);
        sharedPost.setContent(postRequestDto.getContent());
        sharedPost.setCreatedAt(now.toOffsetDateTime());
        sharedPost.setUploadedAt(now.toOffsetDateTime());
        sharedPost.setVisibility(postRequestDto.getVisibility() != null ? postRequestDto.getVisibility() : "all");
        sharedPost.setImageUrl(postRequestDto.getImageUrl() != null ? postRequestDto.getImageUrl() : "");
        sharedPost.setSharedPost(originalPost);

        // 4️⃣ Save post in a single transaction
        postRepository.save(sharedPost);

        // 5️⃣ Prepare response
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


    // update posts (U)
//    @Override
//    public ApiResponse updatedPosts(PostRequestDto postRequestDto) {
//        ZonedDateTime now = ZonedDateTime.now();
//        
//        ApiResponse banResponse = checkBanService.checkBanUser(UUID.fromString(postRequestDto.getId()));
//        if (banResponse != null) {
//            return banResponse;
//        }
//        
//        Post post = postRepository.findByIdAndUserId(postRequestDto.getPostId(), UUID.fromString(postRequestDto.getId()))
//                .orElseThrow(() -> new EntityNotFoundException("You are not allowed to update this post!"));
//
//        post.setContent(postRequestDto.getContent());
//        post.setVisibility(
//                postRequestDto.getVisibility() != null
//                        ? postRequestDto.getVisibility()
//                        : post.getVisibility()
//        );
//        post.setImageUrl(postRequestDto.getImageUrl());
//        post.setUploadedAt(now.toOffsetDateTime());
//
//        postRepository.save(post);
//
//        return ApiResponse.builder()
//                .success(1)
//                .code(HttpStatus.OK.value())
//                .data(post)
//                .message("Post updated successfully!")
//                .build();
//    }
    @Override
    public ApiResponse updatedPosts(PostRequestDto postRequestDto) {
        ZonedDateTime now = ZonedDateTime.now();

        // 1️⃣ Check if user is banned (single fetch)
        ApiResponse banResponse = checkBanService.checkBanUser(UUID.fromString(postRequestDto.getId()));
        if (banResponse != null) {
            return banResponse;
        }

        // 2️⃣ Fetch post with userId to ensure user owns the post
        Post post = postRepository.findByIdAndUserId(
                postRequestDto.getPostId(),
                UUID.fromString(postRequestDto.getId())
        ).orElseThrow(() -> new EntityNotFoundException("You are not allowed to update this post!"));

        // 3️⃣ Update post fields
        post.setContent(postRequestDto.getContent());
        post.setVisibility(
                postRequestDto.getVisibility() != null
                        ? postRequestDto.getVisibility()
                        : post.getVisibility()
        );
        post.setImageUrl(postRequestDto.getImageUrl());
        post.setUploadedAt(now.toOffsetDateTime());

        // 4️⃣ Save updated post (single transaction)
        postRepository.save(post);

        // 5️⃣ Prepare response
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



    // delete posts (D)
//    @Override
//    public ApiResponse deletePosts(final String userId, final Long postId) {
//        
//        ApiResponse banResponse = checkBanService.checkBanUser(UUID.fromString(userId));
//        if (banResponse != null) {
//            return banResponse;
//        }
//        
//        Post post = postRepository.findByIdAndUserId(postId, UUID.fromString(userId))
//                .orElseThrow(() -> new EntityNotFoundException("You are not allowed to delete this post."));
//        
//        // Finally delete the post
//        postRepository.delete(post);
//
//        Map<String, Object> responseData = new HashMap<>();
//        responseData.put("userId", userId);
//        responseData.put("postId", postId);
//
//        return ApiResponse.builder()
//                .success(1)
//                .code(HttpStatus.CREATED.value())
//                .data(responseData)
//                .message("Delete post successfully")
//                .build();
//    }
    @Override
    public ApiResponse deletePosts(final String userId, final Long postId) {

        // 1️⃣ Check if user is banned (single fetch)
        ApiResponse banResponse = checkBanService.checkBanUser(UUID.fromString(userId));
        if (banResponse != null) {
            return banResponse;
        }

        // 2️⃣ Fetch post with userId to ensure user owns the post
        Post post = postRepository.findByIdAndUserId(postId, UUID.fromString(userId))
                .orElseThrow(() -> new EntityNotFoundException("You are not allowed to delete this post."));

        // 3️⃣ Delete post (single transaction)
        postRepository.delete(post);

        // 4️⃣ Prepare response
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
        // Fetch posts with status = "pending"
        List<Post> pendingPosts = postRepository.findByPostStatus("pending");

        // Prepare response data
        Map<String, Object> responseData = new HashMap<>();
        responseData.put("pendingPosts", pendingPosts);

        // Return ApiResponse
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
