package com.example.server.Repository;

import com.example.server.Model.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByPostId(final Long postId);
    Optional<Comment> findById(final Long commentId);
    Optional<Comment> findByUserIdAndId(final UUID userId,final Long commentId);

    List<Comment> findByPostIdIn(List<Long> postIds);
    // Fetch all comments with user, post, parent comment in one query
    @Query("SELECT c FROM Comment c " +
            "LEFT JOIN FETCH c.user " +
            "LEFT JOIN FETCH c.post " +
            "LEFT JOIN FETCH c.commentOn")
    List<Comment> findAllWithUserPostParent();
}
