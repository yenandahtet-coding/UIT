package com.example.server.Repository;

import com.example.server.Model.Post;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {
    Optional<Post> findById(Long postId);
    Optional<Post> findByIdAndUserId(final Long postId, final UUID userId);
    List<Post> findByVisibility(final String visibility);
    List<Post> findByPostStatus(final String postStatus);

    @Query("SELECT p FROM Post p JOIN FETCH p.user")
    List<Post> findAllWithUser();

    @Modifying
    @Transactional
    @Query("UPDATE Post p SET p.postStatus = :status WHERE p.id = :postId")
    int updatePostStatus(Long postId, String status);
}
