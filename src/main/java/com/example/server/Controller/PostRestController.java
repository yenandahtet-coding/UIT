package com.example.server.Controller;

import com.example.server.Config.ApiResponse;
import com.example.server.Config.util.ResponseUtil;
import com.example.server.Service.PostService;
import com.example.server.dto.Request.PostRequestDto;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/posts")
@CrossOrigin(origins = "https://orbi-uit.vercel.app")
public class PostRestController {
    
    private final PostService postService;

    // Create post for user (C)
    @PutMapping("/user/create-post/{id}")
    public ResponseEntity<ApiResponse> createPost(@PathVariable("id") String userId, @RequestBody PostRequestDto postRequestDto) {
        postRequestDto.setId(userId);
        ApiResponse apiResponse = postService.createPost(postRequestDto);
        if (apiResponse != null) {
            return new ResponseEntity<>(apiResponse, HttpStatus.OK);
        } else {
            return new ResponseEntity<>(null, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    // Get all posts with reactions/comments (R)
    @GetMapping("/call-posts")
    public ResponseEntity<ApiResponse> getAllPosts(HttpServletRequest request) {
        return ResponseUtil.buildResponse(request, postService.getAllPosts());
    }
    
    // delete by admin (D)
    @DeleteMapping("/admin/delete-post/{postId}")
    public ResponseEntity<ApiResponse> deleteByAdmin(@PathVariable("postId") Long postId, HttpServletRequest request) {
        return ResponseUtil.buildResponse(request, postService.deletePostsAdmin(postId));
    }
    
    // get post by their visibility tags
    @GetMapping("/user/{visible}")
    public ResponseEntity<ApiResponse> postOptional(@PathVariable("visible") String post_type, HttpServletRequest request) {
        return ResponseUtil.buildResponse(request, postService.fetchPostTag(post_type));
    }
    
    // post sharing (S)
    @PostMapping("/user/{sharedUserId}/share/{originalPostId}")
    public ResponseEntity<ApiResponse> sharePost(@PathVariable("sharedUserId") String sharedUserId, @PathVariable("originalPostId") Long originalPostId, @RequestBody PostRequestDto postRequestDto, HttpServletRequest request) {
        postRequestDto.setId(sharedUserId);
        postRequestDto.setSharedPostId(originalPostId);
        return ResponseUtil.buildResponse(request, postService.sharedPost(postRequestDto));
    }
    
    // post updating (U)
    @PatchMapping("/user/{userId}/post/{postId}")
    public ResponseEntity<ApiResponse> updatePosts(@PathVariable("userId") String userId, @PathVariable("postId") Long postId, @RequestBody PostRequestDto postRequestDto, HttpServletRequest request) {
        postRequestDto.setId(userId);
        postRequestDto.setPostId(postId);
        return ResponseUtil.buildResponse(request, postService.updatedPosts(postRequestDto));
    }
    
    // post deleting (D)
    @DeleteMapping("/user/{userId}/post/{postId}")
    public ResponseEntity<ApiResponse> deletePosts(@PathVariable("userId") String userId, @PathVariable("postId") Long postId, HttpServletRequest request){
        return ResponseUtil.buildResponse(request, postService.deletePosts(userId, postId));
    }
    
    // show all pending post to admin for news & events
    @GetMapping("/admin/pending")
    public ResponseEntity<ApiResponse> getAllPendingPosts(HttpServletRequest request) {
        return ResponseUtil.buildResponse(request, postService.getAllPendingPosts());
    }
    
    // approve the pending posts
    @PostMapping("/admin/approve/{postId}")
    public ResponseEntity<ApiResponse> approvePost(@PathVariable("postId") Long postId, HttpServletRequest request) {
        return ResponseUtil.buildResponse(request, postService.approvePosts(postId));
    }
}
