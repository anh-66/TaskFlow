package com.taskflow.collaboration.client;

import com.taskflow.collaboration.dto.TaskAccessResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.UUID;

@FeignClient(
        name = "task-service",
        url = "${task-service.url}",
        configuration = InternalTokenFeignConfiguration.class)
public interface TaskClient {

    @GetMapping("/internal/tasks/{taskId}/access")
    TaskAccessResponse getTaskAccess(
            @PathVariable String taskId,
            @RequestParam UUID userId);
}
