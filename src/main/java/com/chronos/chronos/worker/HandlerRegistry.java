package com.chronos.chronos.worker;

import com.chronos.chronos.core.JobHandler;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class HandlerRegistry {
    private final Map<String, JobHandler> byQueue = new HashMap<>();

    public HandlerRegistry(List<JobHandler> handlers) {
        handlers.forEach(h -> byQueue.put(h.queue(), h));
    }

    public JobHandler get(String queue) {
        JobHandler h = byQueue.get(queue);
        if (h == null) throw new IllegalStateException("No handler for queue " + queue);
        return h;
    }
}