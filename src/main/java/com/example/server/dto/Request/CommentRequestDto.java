package com.example.server.dto.Request;

import lombok.Data;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@Data
@RequiredArgsConstructor
@Getter
@Setter
public class CommentRequestDto {
    private String comment;
    private String userId;
    private Long postId;
    private Long commentOn;
    
}
