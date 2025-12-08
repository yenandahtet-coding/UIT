package com.example.server.dto.Request;

import lombok.Data;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@Data
@Getter
@Setter
@RequiredArgsConstructor
public class NotificationRequestDto {
    private Long id;
    private Long notificationFor;
    private Long notificationFrom;
    private String type;
    private Boolean seen;
    
}
