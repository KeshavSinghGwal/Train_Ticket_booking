package com.bookbyown.backend.controller;

import com.bookbyown.backend.dto.MessageResponse;
import com.bookbyown.backend.dto.PageResponse;
import com.bookbyown.backend.entity.Notification;
import com.bookbyown.backend.service.NotificationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications")
@Tag(name = "Notifications")
public class NotificationController {
    private final NotificationService service;

    public NotificationController(NotificationService service) { this.service = service; }

    @GetMapping
    public PageResponse<Notification> mine(
            @PageableDefault(size = 20, sort = "createdAt", direction = org.springframework.data.domain.Sort.Direction.DESC)
            Pageable pageable) {
        return PageResponse.of(service.mine(pageable));
    }

    @PostMapping("/{id}/read")
    public MessageResponse markRead(@PathVariable Long id) {
        service.markRead(id);
        return new MessageResponse("Notification marked as read");
    }
}
