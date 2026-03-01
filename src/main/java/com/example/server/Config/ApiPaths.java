    package com.example.server.Config;
    
    public class ApiPaths {
        public static final String[] PUBLIC_ENDPOINTS = {
                "/api/v1/auth/user/**",
                "/api/v1/posts/call-posts",
                "/api/v1/posts/user/**",
                "/api/v1/comments/user/**",
                "/api/v1/notifications/user/**",
                "/api/v1/profiles/**",
                "/api/v1/reactions/user/**",
                "/api/v1/auth/ban_user"
        };
    
        public static final String[] ADMIN_ENDPOINTS = {
                "/api/v1/auth/admin/**",
                "/api/v1/comments/admin/**",
                "/api/v1/notifications/admin/**",
                "/api/v1/reactions/admin/**",
                "/api/v1/posts/admin/pending"
        };
    }
