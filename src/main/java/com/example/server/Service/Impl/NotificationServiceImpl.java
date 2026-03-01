package com.example.server.Service.Impl;

import com.example.server.Config.ApiResponse;
import com.example.server.Config.exceptions.EntityNotFoundException;
import com.example.server.Model.Comment;
import com.example.server.Model.Notification;
import com.example.server.Model.Post;
import com.example.server.Model.User;
import com.example.server.Repository.NotificationRepository;
import com.example.server.Service.NotificationService;
import com.example.server.dto.Request.NotificationRequestDto;
import com.example.server.dto.Response.NotificationResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.*;

@Service
@Transactional
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {
    
    private final NotificationRepository notificationRepository;
    private final SimpMessagingTemplate messagingTemplate;
    
    // get all notification data
    @Override
    @Transactional(readOnly = true)
    public List<Notification> getAllNotify() {
        return notificationRepository.findAll();
    }

    // notify admin that relate with news & events post 
    @Override
    public void notifyAdmin(User userRole, Post post, User user) {
        if(Objects.equals(userRole.getRole(), "ADMIN")) {
            Notification notifyAdmin = new Notification();
            notifyAdmin.setNotificationFor(userRole);
            notifyAdmin.setNotificationFrom(user);
            notifyAdmin.setType("news & events");
            notifyAdmin.setPost(post);
            notificationRepository.save(notifyAdmin);
            
            messagingTemplate.convertAndSend("/topic/admin", notifyAdmin);
        }
    }

    // notify all users expect owner 
    @Async
    @Override
    public void notifyAllUsersExceptAuthor(User author, Post post, List<User> allUsers) {
        List<Notification> notificationsToSave = new ArrayList<>();
        OffsetDateTime now = OffsetDateTime.now();

        // Prepare all data in Memory (Fast)
        for (User user : allUsers) {
            if (!user.getId().equals(author.getId())) {
                Notification notification = new Notification();
                notification.setNotificationFor(user);
                notification.setNotificationFrom(author);
                notification.setType("post");
                notification.setCreatedAt(now);
                notification.setPost(post);

                notificationsToSave.add(notification);
            }
        }

        // Save ALL to DB in ONE single query (Safe)
        if (!notificationsToSave.isEmpty()) {
            notificationRepository.saveAll(notificationsToSave);
        }

        // Send WebSockets (Loop is fine here because it doesn't use the DB)
        for (Notification n : notificationsToSave) {
            messagingTemplate.convertAndSendToUser(
                    n.getNotificationFor().getStudentId(),
                    "/queue/notifications",
                    n
            );
        }
    }
    
    // notify post owner, who is comment at your post
    @Async
    @Override
    public void notifyPostOwner(User user, Post post, String notification_Type) {
        if(!user.getId().equals(post.getUser().getId())) {
            Notification notification = new Notification();
            notification.setNotificationFor(post.getUser());
            notification.setNotificationFrom(user);
            notification.setType(notification_Type);
            notification.setCreatedAt(OffsetDateTime.now());
            notification.setPost(post);
            notificationRepository.save(notification);

            messagingTemplate.convertAndSendToUser(post.getUser().getStudentId(), "/queue/notifications", notification);

        }        
    }
    
    // notify comment owner , who is comment at your comment
    @Async
    @Override
    public void notifyCommentOwner(User user, Comment parentComment, Post post) {
        if (!user.getId().equals(parentComment.getUser().getId())) {
            Notification notification = new Notification();
            notification.setNotificationFor(parentComment.getUser());
            notification.setNotificationFrom(user);
            notification.setType("recomment");
            notification.setCreatedAt(OffsetDateTime.now());
            notification.setPost(post);
            notificationRepository.save(notification);
            
            messagingTemplate.convertAndSendToUser(parentComment.getUser().getStudentId(), "/queue/notifications", notification);
        }
    }
    
    // notifications have already been seen by user 
    @Override
    public ApiResponse haveBeenSeen(NotificationRequestDto notificationRequestDto) {

        // Fetch existing notification by ID
        Notification notification = notificationRepository.findById(notificationRequestDto.getNotificationFor())
                .orElseThrow(() -> new EntityNotFoundException(
                        "Notification not found with id " + notificationRequestDto.getNotificationFor()));

        // Mark as seen
        notification.setSeen(true);
        notificationRepository.save(notification);

        // Prepare response
        Map<String, Object> responseData = new HashMap<>();
        responseData.put("notification_for", notification.getNotificationFor().getId());
        responseData.put("notification_from", notification.getNotificationFrom() != null ? notification.getNotificationFrom().getId() : null);
        responseData.put("type", notification.getType());
        responseData.put("post", notification.getPost() != null ? notification.getPost().getId() : null);
        responseData.put("created_at", notification.getCreatedAt());
        responseData.put("seen", notification.isSeen());

        return ApiResponse.builder()
                .success(1)
                .code(HttpStatus.OK.value())
                .data(responseData)
                .message("Notification seen")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponse fetchAssoNotification(final String userId) {
        List<Object[]> results = notificationRepository.findUserNotificationFor(UUID.fromString(userId));

        List<NotificationResponseDto> notifications = results.stream()
                .map(obj -> new NotificationResponseDto(
                        ((Number) obj[0]).longValue(),
                        (String) obj[1],
                        (String) obj[6],
                        (String) obj[5],
                        obj[2] != null ? ((Number) obj[2]).longValue() : null,
                        // Fix the casting here
                        convertToOffsetDateTime(obj[3]),
                        obj[4] != null && (Boolean) obj[4]
                ))
                .toList();

        return ApiResponse.builder()
                .success(1)
                .code(200)
                .data(notifications)
                .message("Fetched notifications successfully")
                .build();
    }

    private OffsetDateTime convertToOffsetDateTime(Object dateObject) {
        return switch (dateObject) {
            case null -> null;
            case java.sql.Timestamp timestamp -> timestamp.toInstant()
                    .atOffset(java.time.ZoneOffset.UTC);
            case java.time.Instant instant -> instant.atOffset(java.time.ZoneOffset.UTC);
            case OffsetDateTime offsetDateTime -> offsetDateTime;
            default -> throw new IllegalArgumentException("Unsupported date type: " + dateObject.getClass());
        };
    }
    
}
