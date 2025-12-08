package com.example.server.Service.Impl;

import com.example.server.Config.ApiResponse;
import com.example.server.Model.Comment;
import com.example.server.Model.Post;
import com.example.server.Model.User;
import com.example.server.Repository.CommentRepository;
import com.example.server.Repository.PostRepository;
import com.example.server.Repository.UserRepository;
import com.example.server.Service.CheckBanService;
import com.example.server.Service.CommentService;
import com.example.server.Service.NotificationService;
import com.example.server.dto.Request.CommentRequestDto;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {

    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final NotificationService notificationService;
    private final CheckBanService checkBanService;

//    @Override
//    public ApiResponse makeComment(CommentRequestDto commentRequestDto){
//        ZonedDateTime now = ZonedDateTime.now();
//        String notification_Type = "comment";
//
//        User user = userRepository.findById(UUID.fromString(commentRequestDto.getUserId()))
//                .orElseThrow(() -> new EntityNotFoundException("User not found"));
//
//        Post post = postRepository.findById(commentRequestDto.getPostId())
//                .orElseThrow(() -> new EntityNotFoundException("Post not found"));
//
//        ApiResponse banResponse = checkBanService.checkUserStatus(user);
//        if (banResponse != null) {
//            return banResponse;
//        }
//
//        Comment comment = new Comment();
//        comment.setUser(user);
//        comment.setPost(post);
//        comment.setCommentText(commentRequestDto.getComment());
//        comment.setCreatedAt(now.toOffsetDateTime());
//        commentRepository.save(comment);
//
//        // notify all users except author
//        notificationService.notifyPostOwner(user, post, notification_Type);
//
//        Map<String, Object> responseData = new HashMap<>();
//        responseData.put("userId", comment.getUser().getId());
//        responseData.put("postId", comment.getPost().getId());
//        responseData.put("comment", comment);
//
//        return ApiResponse.builder()
//                .success(1)
//                .code(HttpStatus.CREATED.value())
//                .data(responseData)
//                .message("Comment to a post")
//                .build();
//    }
    @Override
    public ApiResponse makeComment(CommentRequestDto commentRequestDto) {
    ZonedDateTime now = ZonedDateTime.now();
    String notificationType = "comment";

    // 1️⃣ Fetch user and post once (single connection each)
    User user = userRepository.findById(UUID.fromString(commentRequestDto.getUserId()))
            .orElseThrow(() -> new EntityNotFoundException("User not found"));

    Post post = postRepository.findById(commentRequestDto.getPostId())
            .orElseThrow(() -> new EntityNotFoundException("Post not found"));

    // 2️⃣ Check if user is banned
    ApiResponse banResponse = checkBanService.checkUserStatus(user);
    if (banResponse != null) {
        return banResponse;
    }

    // 3️⃣ Create comment
    Comment comment = new Comment();
    comment.setUser(user);
    comment.setPost(post);
    comment.setCommentText(commentRequestDto.getComment());
    comment.setCreatedAt(now.toOffsetDateTime());

    // 4️⃣ Save comment (single transaction)
    commentRepository.save(comment);

    // 5️⃣ Notify post owner (non-blocking is preferred in production)
    notificationService.notifyPostOwner(user, post, notificationType);

    // 6️⃣ Prepare response
    Map<String, Object> responseData = new HashMap<>();
    responseData.put("userId", user.getId());
    responseData.put("postId", post.getId());
    responseData.put("comment", comment.getCommentText());

    return ApiResponse.builder()
            .success(1)
            .code(HttpStatus.CREATED.value())
            .data(responseData)
            .message("Comment added to post successfully")
            .build();
}


//    @Override
//    public ApiResponse reCreateComment(CommentRequestDto commentRequestDto){
//        ZonedDateTime now = ZonedDateTime.now();
//
//        User user = userRepository.findById(UUID.fromString(commentRequestDto.getUserId()))
//                .orElseThrow(() -> new EntityNotFoundException("User not found"));
//        
//        ApiResponse banResponse = checkBanService.checkUserStatus(user);
//        if (banResponse != null) {
//            return banResponse;
//        }
//
//        Post post = postRepository.findById(commentRequestDto.getPostId())
//                .orElseThrow(() -> new EntityNotFoundException("Post not found"));
//
//        Comment parentComment  = commentRepository.findById(commentRequestDto.getCommentOn())
//                .orElseThrow(() -> new EntityNotFoundException("Comment not found"));
//
//        Comment comment = new Comment();
//        comment.setUser(user);
//        comment.setPost(post);
//        comment.setCommentText(commentRequestDto.getComment());
//        comment.setCreatedAt(now.toOffsetDateTime());
//        comment.setCommentOn(parentComment);
//        commentRepository.save(comment);
//
//        // notify all users except author
//        notificationService.notifyCommentOwner(user, parentComment, post);
//
//        Map<String, Object> responseData = new HashMap<>();
//        responseData.put("userId", comment.getUser().getId());
//        responseData.put("postId", comment.getPost().getId());
//        responseData.put("comment", comment);
//        responseData.put("commentOn", comment.getCommentOn());
//        responseData.put("createdAt", comment.getCreatedAt());
//
//        return ApiResponse.builder()
//                .success(1)
//                .code(HttpStatus.CREATED.value())
//                .data(responseData)
//                .message("Comment to a parent comment")
//                .build();
//    }
    @Override
    public ApiResponse reCreateComment(CommentRequestDto commentRequestDto) {
        ZonedDateTime now = ZonedDateTime.now();
    
        // Fetch user once
        User user = userRepository.findById(UUID.fromString(commentRequestDto.getUserId()))
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
    
        // Check if user is banned
        ApiResponse banResponse = checkBanService.checkUserStatus(user);
        if (banResponse != null) {
            return banResponse;
        }
    
        // Fetch post and parent comment (single fetch each)
        Post post = postRepository.findById(commentRequestDto.getPostId())
                .orElseThrow(() -> new EntityNotFoundException("Post not found"));
    
        Comment parentComment = commentRepository.findById(commentRequestDto.getCommentOn())
                .orElseThrow(() -> new EntityNotFoundException("Parent comment not found"));
    
        // Create new comment (child comment)
        Comment comment = new Comment();
        comment.setUser(user);
        comment.setPost(post);
        comment.setCommentText(commentRequestDto.getComment());
        comment.setCreatedAt(now.toOffsetDateTime());
        comment.setCommentOn(parentComment);
    
        // Save new comment (single transaction)
        commentRepository.save(comment);
    
        // Notify parent comment owner (optional: async for large scale)
        notificationService.notifyCommentOwner(user, parentComment, post);
    
        // Prepare response
        Map<String, Object> responseData = new HashMap<>();
        responseData.put("userId", user.getId());
        responseData.put("postId", post.getId());
        responseData.put("comment", comment.getCommentText());
        responseData.put("commentOn", parentComment.getId());
        responseData.put("createdAt", comment.getCreatedAt());
    
        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.CREATED.value())
                .data(responseData)
                .message("Comment added to a parent comment successfully")
                .build();
    }


//    @Override
//    @Transactional(readOnly = true)
//    public ApiResponse getAllComments() {
//        List<Comment> comments = commentRepository.findAll();
//
//        List<Map<String, Object>> commentList = comments.stream().map(comment -> {
//            Map<String, Object> map = new HashMap<>();
//            map.put("id", comment.getId());
//            map.put("comment", comment.getCommentText());
//            map.put("createdAt", comment.getCreatedAt());
//            map.put("userId", comment.getUser().getId());
//            map.put("postId", comment.getPost().getId());
//            map.put("commentOn", comment.getCommentOn() != null ? comment.getCommentOn().getId() : null);
//            return map;
//        }).toList();
//
//        return ApiResponse.builder()
//                .success(1)
//                .code(HttpStatus.CREATED.value())
//                .data(commentList)
//                .message("Fetch all comment")
//                .build();
//    }
    @Override
    @Transactional(readOnly = true)
    public ApiResponse getAllComments() {
    
        // 1️⃣ Fetch all comments with user, post, parent in single query
        List<Comment> comments = commentRepository.findAllWithUserPostParent();
    
        // 2️⃣ Map to response
        List<Map<String, Object>> commentList = comments.stream().map(comment -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", comment.getId());
            map.put("comment", comment.getCommentText());
            map.put("createdAt", comment.getCreatedAt());
            map.put("userId", comment.getUser().getId());
            map.put("postId", comment.getPost().getId());
            map.put("commentOn", comment.getCommentOn() != null ? comment.getCommentOn().getId() : null);
            return map;
        }).toList();
    
        // 3️⃣ Response
        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.OK.value())
                .data(commentList)
                .message("Fetched all comments successfully")
                .build();
    }



    @Override
    public ApiResponse deleteComment(final String userId, final Long commentId) {

        ApiResponse banResponse = checkBanService.checkBanUser(UUID.fromString(userId));
        if (banResponse != null) {
            return banResponse;
        }
        
        Comment comment = commentRepository.findByUserIdAndId(UUID.fromString(userId), commentId)
                .orElseThrow(() -> new EntityNotFoundException("Comment not found or does not belong to user"));

        commentRepository.delete(comment);

        Map<String, Object> responseData = new HashMap<>();
        responseData.put("userId", userId);
        responseData.put("commentId", commentId);

        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.CREATED.value())
                .data(responseData)
                .message("Delete comment")
                .build();
    }

}
